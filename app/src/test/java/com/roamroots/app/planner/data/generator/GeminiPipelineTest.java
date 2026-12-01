package com.roamroots.app.planner.data.generator;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import com.google.gson.Gson;
import com.roamroots.app.catalog.domain.Categories;
import com.roamroots.app.catalog.domain.Place;
import com.roamroots.app.planner.data.llm.FakeLlmClient;
import com.roamroots.app.planner.data.llm.LlmErrorClassifier;
import com.roamroots.app.planner.data.llm.JsonText;
import com.roamroots.app.planner.data.llm.LlmClient;
import com.roamroots.app.planner.data.llm.LlmSchema;
import com.roamroots.app.planner.domain.generator.ItineraryGenerator;
import com.roamroots.app.planner.domain.generator.PlaceScorer;
import com.roamroots.app.planner.domain.model.DraftPlan;
import com.roamroots.app.planner.domain.model.GenerationException;
import com.roamroots.app.planner.domain.model.PlanError;
import com.roamroots.app.planner.domain.model.PlanSource;
import com.roamroots.app.planner.domain.model.TripRequest;
import com.roamroots.app.planner.domain.policy.BudgetPolicy;
import com.roamroots.app.planner.domain.policy.TravelPolicy;
import com.roamroots.app.testutil.TestData;

import org.junit.Test;

import java.io.IOException;
import java.net.SocketTimeoutException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CancellationException;
import java.util.concurrent.ExecutionException;

public class GeminiPipelineTest {
    private final TravelPolicy policy = TravelPolicy.defaults();
    private final List<Place> candidates = TestData.threeZones();

    private GeminiItineraryGenerator geminiWith(LlmClient client) {
        return new GeminiItineraryGenerator(client, new PromptBuilder(policy),
                new DraftPlanParser(new Gson()), new DraftPlanValidator(policy),
                new PlaceScorer(BudgetPolicy.defaults()), policy);
    }

    private static String json(String... days) {
        StringBuilder sb = new StringBuilder("{\"days\":[");
        for (int i = 0; i < days.length; i++) {
            if (i > 0) {
                sb.append(',');
            }
            sb.append("{\"dayNumber\":").append(i + 1).append(",\"placeIds\":[").append(days[i]).append("]}");
        }
        return sb.append("]}").toString();
    }

    private void assertInvalid(String raw, TripRequest req) {
        try {
            geminiWith(FakeLlmClient.returning(raw)).generate(req, candidates);
            org.junit.Assert.fail("phải ném INVALID_RESPONSE");
        } catch (GenerationException e) {
            assertEquals(PlanError.INVALID_RESPONSE, e.getReason());
        }
    }

    @Test
    public void validResponseBecomesAnAiDraft() throws Exception {
        String raw = json("\"c-benthanh\",\"c-food1\",\"c-dinhdoclap\",\"c-baotang\"",
                "\"l-binhtay\",\"l-thienhau\",\"l-food1\",\"l-chualon\"");
        DraftPlan plan = geminiWith(FakeLlmClient.returning(raw)).generate(TestData.request(2), candidates);
        assertEquals(PlanSource.AI, plan.getSource());
        assertEquals(2, plan.getDays().size());
        assertEquals("c-benthanh", plan.getDays().get(0).get(0).getId());
    }

    @Test
    public void hallucinatedAndDuplicateIdsAreDropped() throws Exception {
        String raw = json("\"c-benthanh\",\"khong-co-that\",\"c-food1\",\"c-dinhdoclap\",\"c-baotang\"",
                "\"c-benthanh\",\"l-binhtay\",\"l-thienhau\",\"l-food1\",\"l-chualon\"");
        DraftPlan plan = geminiWith(FakeLlmClient.returning(raw)).generate(TestData.request(2), candidates);
        for (List<Place> day : plan.getDays()) {
            for (Place p : day) {
                assertFalse(p.getId().equals("khong-co-that"));
            }
        }
        int benThanh = 0;
        for (List<Place> day : plan.getDays()) {
            for (Place p : day) {
                if (p.getId().equals("c-benthanh")) {
                    benThanh++;
                }
            }
        }
        assertEquals("trùng chỉ giữ lần đầu", 1, benThanh);
    }

    @Test
    public void dayIsCappedAtMaxPlaces() throws Exception {
        String raw = json("\"c-benthanh\",\"c-nhathoducba\",\"c-dinhdoclap\",\"c-baotang\","
                + "\"c-nguyenhue\",\"c-food1\",\"c-food2\",\"l-binhtay\",\"l-thienhau\"");
        DraftPlan plan = geminiWith(FakeLlmClient.returning(raw)).generate(TestData.request(1), candidates);
        assertEquals(policy.maxPlacesPerDay, plan.getDays().get(0).size());
    }

    @Test
    public void markdownFencesAreStripped() throws Exception {
        String raw = "```json\n" + json("\"c-benthanh\",\"c-food1\",\"c-dinhdoclap\",\"c-baotang\"") + "\n```";
        DraftPlan plan = geminiWith(FakeLlmClient.returning(raw)).generate(TestData.request(1), candidates);
        assertEquals(4, plan.getTotalPlaces());
    }

    @Test
    public void brokenResponsesAreInvalid() {
        TripRequest two = TestData.request(2);
        assertInvalid("không phải json", two);
        assertInvalid("", two);
        assertInvalid(null, two);
        assertInvalid("{\"days\":[]}", two);
        assertInvalid("{\"sai\":1}", two);
        // sai số ngày: yêu cầu 2 ngày nhưng AI chỉ trả 1
        assertInvalid(json("\"c-benthanh\",\"c-food1\",\"c-dinhdoclap\",\"c-baotang\""), two);
        // một ngày không còn điểm hợp lệ nào
        assertInvalid(json("\"c-benthanh\",\"c-food1\",\"c-dinhdoclap\",\"c-baotang\"", "\"x\",\"y\""), two);
    }

    @Test
    public void tooFewValidPlacesFailsTheCoverageRule() {
        // mục tiêu 2 ngày x 4 = 8; cần >= 60% => 5 điểm. Chỉ 2 điểm hợp lệ => lỗi.
        assertInvalid(json("\"c-benthanh\"", "\"l-binhtay\""), TestData.request(2));
    }

    @Test
    public void promptContainsEveryCandidateIdAndTheAntiHallucinationRule() throws Exception {
        FakeLlmClient fake = FakeLlmClient.returning(
                json("\"c-benthanh\",\"c-food1\",\"c-dinhdoclap\",\"c-baotang\""));
        geminiWith(fake).generate(TestData.request(1), candidates);
        String prompt = fake.getLastPrompt();
        for (Place p : candidates) {
            assertTrue("prompt có id " + p.getId(), prompt.contains(p.getId()));
        }
        assertTrue(prompt.contains("CHỈ dùng id"));
        assertEquals(1, fake.getCalls());
    }

    @Test
    public void promptContainsNoFreeTextFromTheUser() {
        String prompt = new PromptBuilder(policy).build(TestData.request(2), candidates);
        assertTrue(prompt.contains("2 ngày"));
        assertTrue(prompt.contains("DANH SÁCH ỨNG VIÊN"));
    }

    @Test
    public void largeCatalogIsTrimmedButKeepsFood() {
        List<Place> many = new ArrayList<>();
        for (int i = 0; i < 150; i++) {
            many.add(TestData.place(String.format("p%03d", i), Categories.HERITAGE, "z", 10.77, 106.69));
        }
        many.add(Place.builder("food-low").category(Categories.FOOD).rating(1.0f).build());
        many.add(Place.builder("food-low2").category(Categories.FOOD).rating(1.0f).build());
        GeminiItineraryGenerator g = geminiWith(FakeLlmClient.returning("{}"));
        List<Place> sent = g.trimForPrompt(many, TestData.request(2));
        assertTrue(sent.size() <= policy.maxPromptCandidates + 2);
        int foods = 0;
        for (Place p : sent) {
            if (p.isFood()) {
                foods++;
            }
        }
        assertTrue("đủ ít nhất một điểm ẩm thực mỗi ngày", foods >= 2);
    }

    // ------------------------------------------------------------------ dự phòng

    private static final class Spy implements ItineraryGenerator {
        int calls;
        private final DraftPlan result;

        Spy(DraftPlan result) {
            this.result = result;
        }

        @Override
        public DraftPlan generate(TripRequest r, List<Place> c) {
            calls++;
            return result;
        }
    }

    private final DraftPlan secondaryPlan = new DraftPlan(
            java.util.Collections.singletonList(java.util.Collections.singletonList(candidates.get(0))),
            PlanSource.RULE);

    @Test
    public void fallbackUsesSecondaryWhenPrimaryFails() throws Exception {
        Spy secondary = new Spy(secondaryPlan);
        final List<PlanError> reasons = new ArrayList<>();
        FallbackItineraryGenerator fb = new FallbackItineraryGenerator(
                geminiWith(FakeLlmClient.failing(new GenerationException(PlanError.TIMEOUT))), secondary,
                new FallbackItineraryGenerator.Listener() {
                    @Override
                    public void onPrimaryFailed(PlanError reason, Throwable cause) {
                        reasons.add(reason);
                    }
                });
        DraftPlan plan = fb.generate(TestData.request(1), candidates);
        assertEquals(PlanSource.RULE, plan.getSource());
        assertEquals(1, secondary.calls);
        assertEquals(PlanError.TIMEOUT, reasons.get(0));
    }

    @Test
    public void fallbackCatchesUnexpectedRuntimeErrors() throws Exception {
        Spy secondary = new Spy(secondaryPlan);
        final List<PlanError> reasons = new ArrayList<>();
        ItineraryGenerator boom = new ItineraryGenerator() {
            @Override
            public DraftPlan generate(TripRequest r, List<Place> c) {
                throw new IllegalStateException("bug");
            }
        };
        FallbackItineraryGenerator fb = new FallbackItineraryGenerator(boom, secondary,
                new FallbackItineraryGenerator.Listener() {
                    @Override
                    public void onPrimaryFailed(PlanError reason, Throwable cause) {
                        reasons.add(reason);
                    }
                });
        assertNotNull(fb.generate(TestData.request(1), candidates));
        assertEquals(PlanError.UNKNOWN, reasons.get(0));
    }

    @Test
    public void fallbackDoesNotSwallowCancellation() throws Exception {
        Spy secondary = new Spy(secondaryPlan);
        ItineraryGenerator cancelled = new ItineraryGenerator() {
            @Override
            public DraftPlan generate(TripRequest r, List<Place> c) {
                throw new CancellationException();
            }
        };
        try {
            new FallbackItineraryGenerator(cancelled, secondary).generate(TestData.request(1), candidates);
            org.junit.Assert.fail("phải truyền tiếp CancellationException");
        } catch (CancellationException expected) {
            assertEquals("không được chạy bộ dự phòng sau khi hủy", 0, secondary.calls);
        }
    }

    @Test
    public void fallbackStopsIfInterruptedAfterPrimaryFailure() throws Exception {
        Spy secondary = new Spy(secondaryPlan);
        ItineraryGenerator failsAndInterrupts = new ItineraryGenerator() {
            @Override
            public DraftPlan generate(TripRequest r, List<Place> c) throws GenerationException {
                Thread.currentThread().interrupt();
                throw new GenerationException(PlanError.NO_NETWORK);
            }
        };
        try {
            new FallbackItineraryGenerator(failsAndInterrupts, secondary)
                    .generate(TestData.request(1), candidates);
            org.junit.Assert.fail("phải hủy");
        } catch (CancellationException expected) {
            assertEquals(0, secondary.calls);
        }
    }

    // ------------------------------------------------------------------ lỗi mạng, JSON, schema

    @Test
    public void classifierMapsErrorsToPlanErrors() {
        assertEquals(PlanError.TIMEOUT, LlmErrorClassifier.classify(new SocketTimeoutException("x")));
        assertEquals(PlanError.TIMEOUT, LlmErrorClassifier.classify(new java.util.concurrent.TimeoutException()));
        assertEquals(PlanError.NO_NETWORK, LlmErrorClassifier.classify(
                new ExecutionException(new IOException("Unable to resolve host"))));
        assertEquals(PlanError.RATE_LIMITED, LlmErrorClassifier.classify(new RuntimeException("HTTP 429 too many")));
        assertEquals(PlanError.RATE_LIMITED, LlmErrorClassifier.classify(new RuntimeException("503 overloaded")));
        assertEquals(PlanError.RATE_LIMITED, LlmErrorClassifier.classify(
                new ExecutionException(new RuntimeException("Quota exceeded"))));
        assertEquals(PlanError.INVALID_RESPONSE, LlmErrorClassifier.classify(new RuntimeException("lạ")));
    }

    @Test
    public void stripCodeFences() {
        assertEquals("{\"a\":1}", JsonText.stripCodeFences("```json\n{\"a\":1}\n```"));
        assertEquals("{\"a\":1}", JsonText.stripCodeFences("```\n{\"a\":1}\n```"));
        assertEquals("{\"a\":1}", JsonText.stripCodeFences("  {\"a\":1}  "));
        assertEquals("", JsonText.stripCodeFences(null));
    }

    @Test
    public void responseSchemaIsDaysArrayOfObjects() {
        String s = new PromptBuilder(policy).responseSchema().toJson();
        assertEquals("{\"type\":\"OBJECT\",\"properties\":{\"days\":{\"type\":\"ARRAY\",\"items\":"
                + "{\"type\":\"OBJECT\",\"properties\":{\"dayNumber\":{\"type\":\"INTEGER\"},"
                + "\"placeIds\":{\"type\":\"ARRAY\",\"items\":{\"type\":\"STRING\"}}},"
                + "\"required\":[\"dayNumber\",\"placeIds\"]}}},\"required\":[\"days\"]}", s);
        assertEquals(LlmSchema.Type.OBJECT, new PromptBuilder(policy).responseSchema().getType());
    }
}
