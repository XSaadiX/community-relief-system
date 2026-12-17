package com.relief.requests;

import com.relief.notifications.observer.ReliefEventBus;
import com.relief.requests.adapter.CsvPartnerAdapter;
import com.relief.requests.adapter.JsonPartnerAdapter;
import com.relief.requests.adapter.PartnerRequestImporter;
import com.relief.requests.adapter.PipeFeedPartnerAdapter;
import com.relief.requests.factory.AssistanceRequest;
import com.relief.requests.factory.AssistanceRequestCreator;
import com.relief.requests.factory.FoodAssistanceRequest;
import com.relief.requests.factory.FoodRequestCreator;
import com.relief.requests.factory.HygieneAssistanceRequest;
import com.relief.requests.factory.HygieneRequestCreator;
import com.relief.requests.factory.ShelterAssistanceRequest;
import com.relief.requests.factory.ShelterRequestCreator;
import com.relief.shared.enums.ReliefEventType;
import com.relief.shared.enums.RequestCategory;
import com.relief.shared.enums.RequestStatus;
import com.relief.shared.enums.UrgencyLevel;
import com.relief.shared.exceptions.InvalidStateTransitionException;
import com.relief.shared.exceptions.ValidationException;
import com.relief.shared.model.ReliefEvent;
import com.relief.shared.model.RequestIntakeDTO;
import com.relief.shared.model.RequestSummary;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** Member 3 tests: Factory Method (request creators) + Adapter (CSV/JSON/PIPE importers). */
class RequestFactoryAdapterTest {

    private static String sample(String fileName) throws IOException {
        try (InputStream in = RequestFactoryAdapterTest.class.getResourceAsStream("/sample-data/" + fileName)) {
            assertNotNull(in, "Missing sample file " + fileName);
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    private static RequestIntakeDTO dto(RequestCategory cat, UrgencyLevel urg, int hh, String sku, int qty, String notes) {
        return new RequestIntakeDTO("PART-01", cat, urg, hh, sku, qty, notes, "MANUAL");
    }

    // 1
    @Test
    void foodCreatorProducesFoodAssistanceRequestAndValidatesRules() {
        AssistanceRequestCreator creator = new FoodRequestCreator();
        AssistanceRequest ok = creator.processIntake("REQ-900",
                dto(RequestCategory.FOOD, UrgencyLevel.HIGH, 10, "KIT-FOOD-FAM", 40, "Halal, cold storage"));
        assertInstanceOf(FoodAssistanceRequest.class, ok);
        assertEquals(RequestCategory.FOOD, ok.getCategory());
        assertEquals(RequestStatus.SUBMITTED, ok.getStatus());
        assertTrue(((FoodAssistanceRequest) ok).getComplianceSummary().contains("halal"));

        // 41 units for 10 households breaks the 4-per-household rule
        assertThrows(ValidationException.class, () -> creator.processIntake("REQ-901",
                dto(RequestCategory.FOOD, UrgencyLevel.LOW, 10, "KIT-FOOD-FAM", 41, "")));
        // wrong SKU prefix
        assertThrows(ValidationException.class, () -> creator.processIntake("REQ-902",
                dto(RequestCategory.FOOD, UrgencyLevel.LOW, 10, "XYZ-123", 5, "")));
    }

    // 2
    @Test
    void shelterCreatorRejectsCriticalRequestWithoutHazardNotes() {
        AssistanceRequestCreator creator = new ShelterRequestCreator();
        ValidationException ex = assertThrows(ValidationException.class, () -> creator.processIntake("REQ-910",
                dto(RequestCategory.SHELTER, UrgencyLevel.CRITICAL, 5, "ITM-BLANKET", 10, "  ")));
        assertTrue(ex.getMessage().contains("CRITICAL"));

        AssistanceRequest ok = creator.processIntake("REQ-911",
                dto(RequestCategory.SHELTER, UrgencyLevel.CRITICAL, 5, "ITM-BLANKET", 10, "Roof collapsed, storm tonight"));
        assertInstanceOf(ShelterAssistanceRequest.class, ok);
    }

    @Test
    void hygieneCreatorEnforcesQuantityCapAndCriticalSanitationNote() {
        AssistanceRequestCreator creator = new HygieneRequestCreator();
        assertInstanceOf(HygieneAssistanceRequest.class, creator.processIntake("REQ-920",
                dto(RequestCategory.HYGIENE, UrgencyLevel.MEDIUM, 3, "ITM-SOAP", 500, "")));
        assertThrows(ValidationException.class, () -> creator.processIntake("REQ-921",
                dto(RequestCategory.HYGIENE, UrgencyLevel.MEDIUM, 3, "ITM-SOAP", 501, "")));
        assertThrows(ValidationException.class, () -> creator.processIntake("REQ-922",
                dto(RequestCategory.HYGIENE, UrgencyLevel.CRITICAL, 3, "ITM-SOAP", 10, "")));
    }

    // 3
    @Test
    void csvAdapterImportsSamplePartnerAFileIntoCanonicalDTOs() throws IOException {
        PartnerRequestImporter adapter = new CsvPartnerAdapter();
        assertEquals("CSV", adapter.getSupportedFormat());
        List<RequestIntakeDTO> dtos = adapter.importRequests(sample("partner_a.csv"));
        assertEquals(2, dtos.size());
        RequestIntakeDTO first = dtos.get(0);
        assertEquals("PART-01", first.partnerId());
        assertEquals(RequestCategory.FOOD, first.category());
        assertEquals(UrgencyLevel.HIGH, first.urgency());
        assertEquals(30, first.householdCount());
        assertEquals("KIT-FOOD-FAM", first.itemOrKitId());
        assertEquals(20, first.requestedQuantity());
        assertEquals("CSV", first.sourceFormat());
        assertEquals("ITM-WATER", dtos.get(1).itemOrKitId());
    }

    // 4
    @Test
    void jsonAdapterImportsSamplePartnerBFileIntoCanonicalDTOs() throws IOException {
        PartnerRequestImporter adapter = new JsonPartnerAdapter();
        assertEquals("JSON", adapter.getSupportedFormat());
        List<RequestIntakeDTO> dtos = adapter.importRequests(sample("partner_b.json"));
        assertEquals(2, dtos.size());
        RequestIntakeDTO first = dtos.get(0);
        assertEquals("PART-02", first.partnerId());
        assertEquals(RequestCategory.SHELTER, first.category());
        assertEquals(UrgencyLevel.CRITICAL, first.urgency());
        assertEquals(18, first.householdCount());
        assertEquals("ITM-BLANKET", first.itemOrKitId());
        assertEquals(36, first.requestedQuantity());
        assertEquals("JSON", first.sourceFormat());
        assertEquals("ITM-TARP", dtos.get(1).itemOrKitId());
    }

    // 5
    @Test
    void pipeAdapterImportsSamplePartnerCFileIntoCanonicalDTOs() throws IOException {
        PartnerRequestImporter adapter = new PipeFeedPartnerAdapter();
        assertEquals("PIPE", adapter.getSupportedFormat());
        List<RequestIntakeDTO> dtos = adapter.importRequests(sample("partner_c.txt"));
        assertEquals(2, dtos.size());
        RequestIntakeDTO first = dtos.get(0);
        assertEquals("PART-03", first.partnerId());
        assertEquals(RequestCategory.HYGIENE, first.category());
        assertEquals(UrgencyLevel.HIGH, first.urgency());
        assertEquals(22, first.householdCount());
        assertEquals("ITM-SOAP", first.itemOrKitId());
        assertEquals(44, first.requestedQuantity());
        assertEquals("PIPE", first.sourceFormat());
        assertEquals("ITM-FIRSTAID", dtos.get(1).itemOrKitId());
    }

    // 6
    @Test
    void approveAndRejectUpdateStatusAndRequireRejectionReason() {
        List<ReliefEvent> events = new ArrayList<>();
        ReliefEventBus bus = new ReliefEventBus();
        bus.subscribe(events::add);
        DefaultRequestService service = new DefaultRequestService(bus);

        RequestSummary a = service.createAndSubmitRequest(
                dto(RequestCategory.FOOD, UrgencyLevel.HIGH, 5, "ITM-RICE", 10, ""));
        RequestSummary b = service.createAndSubmitRequest(
                dto(RequestCategory.HYGIENE, UrgencyLevel.LOW, 5, "ITM-SOAP", 10, ""));
        assertEquals(RequestStatus.SUBMITTED, a.status());

        // rejection reason is mandatory
        assertThrows(ValidationException.class, () -> service.rejectRequest(b.requestId(), "  "));
        assertEquals(RequestStatus.SUBMITTED, statusOf(service, b.requestId()));

        assertEquals(RequestStatus.APPROVED, service.approveRequest(a.requestId(), "").status());
        RequestSummary rejected = service.rejectRequest(b.requestId(), "Partner not verified");
        assertEquals(RequestStatus.REJECTED, rejected.status());
        assertEquals("Partner not verified", rejected.reviewReason());

        // only SUBMITTED requests can be reviewed
        assertThrows(InvalidStateTransitionException.class, () -> service.approveRequest(b.requestId(), "x"));
        assertThrows(InvalidStateTransitionException.class, () -> service.rejectRequest(a.requestId(), "x"));

        assertTrue(events.stream().anyMatch(e -> e.type() == ReliefEventType.REQUEST_APPROVED));
        assertTrue(events.stream().anyMatch(e -> e.type() == ReliefEventType.REQUEST_REJECTED));
    }

    // 7
    @Test
    void malformedPayloadThrowsValidationException() {
        assertThrows(ValidationException.class, () -> new CsvPartnerAdapter().importRequests("partner_id,category\nPART-01,FOOD"));
        assertThrows(ValidationException.class, () -> new CsvPartnerAdapter().importRequests("PART-01,FOOD,HIGH,abc,KIT-FOOD-FAM,20,x"));
        assertThrows(ValidationException.class, () -> new CsvPartnerAdapter().importRequests("PART-01,TOYS,HIGH,5,ITM-X,20,x"));
        assertThrows(ValidationException.class, () -> new JsonPartnerAdapter().importRequests("this is { not json"));
        assertThrows(ValidationException.class, () -> new JsonPartnerAdapter().importRequests("{\"agency\":\"x\"}"));
        assertThrows(ValidationException.class, () -> new JsonPartnerAdapter().importRequests(
                "{\"records\":[{\"orgCode\":\"P\",\"aidType\":\"FOOD\",\"priority\":\"LOW\",\"families\":2,\"units\":3}]}"));
        assertThrows(ValidationException.class, () -> new PipeFeedPartnerAdapter().importRequests("PART-03|HYGIENE|HIGH"));
        assertThrows(ValidationException.class, () -> new PipeFeedPartnerAdapter().importRequests("   "));
    }

    @Test
    void importPartnerBatchRoutesThroughAdapterAndFactoryAndIsAtomic() throws IOException {
        DefaultRequestService service = new DefaultRequestService(null);
        int before = service.listAllRequests().size();

        List<RequestSummary> csv = service.importPartnerBatch("csv", sample("partner_a.csv"));
        List<RequestSummary> json = service.importPartnerBatch("JSON", sample("partner_b.json"));
        List<RequestSummary> pipe = service.importPartnerBatch("Pipe", sample("partner_c.txt"));
        assertEquals(2, csv.size());
        assertEquals(2, json.size());
        assertEquals(2, pipe.size());
        assertEquals(before + 6, service.listAllRequests().size());
        assertTrue(csv.stream().allMatch(r -> r.status() == RequestStatus.SUBMITTED));

        // second row breaks the food rule (4 units/household) -> nothing imported at all
        String badBatch = "PART-01,FOOD,HIGH,10,KIT-FOOD-FAM,10,ok\nPART-01,FOOD,HIGH,1,KIT-FOOD-FAM,99,too many";
        int count = service.listAllRequests().size();
        assertThrows(ValidationException.class, () -> service.importPartnerBatch("CSV", badBatch));
        assertEquals(count, service.listAllRequests().size());

        assertThrows(ValidationException.class, () -> service.importPartnerBatch("XML", "<x/>"));
        assertThrows(ValidationException.class, () -> service.importPartnerBatch(null, "x"));
    }

    @Test
    void failedValidationDoesNotConsumeRequestId() {
        DefaultRequestService service = new DefaultRequestService(null);
        int n = service.listAllRequests().size();
        assertThrows(ValidationException.class, () -> service.createAndSubmitRequest(
                dto(RequestCategory.SHELTER, UrgencyLevel.CRITICAL, 2, "ITM-TARP", 2, "")));
        RequestSummary ok = service.createAndSubmitRequest(
                dto(RequestCategory.SHELTER, UrgencyLevel.LOW, 2, "ITM-TARP", 2, ""));
        assertEquals(String.format("REQ-%03d", n + 1), ok.requestId());
    }

    private static RequestStatus statusOf(DefaultRequestService s, String id) {
        return s.listAllRequests().stream().filter(r -> r.requestId().equals(id)).findFirst().orElseThrow().status();
    }
}
