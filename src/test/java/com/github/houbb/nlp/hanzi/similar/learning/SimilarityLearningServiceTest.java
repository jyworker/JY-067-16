
package com.github.houbb.nlp.hanzi.similar.learning;

import com.github.houbb.nlp.hanzi.similar.learning.model.FeedbackEvent;
import com.github.houbb.nlp.hanzi.similar.learning.persistence.FilePersistenceService;
import com.github.houbb.nlp.hanzi.similar.learning.service.SimilarityLearningService;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

import static org.junit.Assert.*;

/**
 * 相似度学习服务测试
 *
 * @since 1.4.0
 */
public class SimilarityLearningServiceTest {

    private static final String TEST_PERSISTENCE_FILE = "target/test_data/test_similarity.txt";

    private SimilarityLearningService learningService;

    @Before
    public void setUp() throws IOException {
        Path path = Paths.get(TEST_PERSISTENCE_FILE);
        Path parent = path.getParent();
        if (parent != null && !Files.exists(parent)) {
            Files.createDirectories(parent);
        }
        Files.deleteIfExists(path);

        learningService = new SimilarityLearningService(0.1, 0.0, 1.0);
    }

    @After
    public void tearDown() {
        try {
            Files.deleteIfExists(Paths.get(TEST_PERSISTENCE_FILE));
        } catch (IOException e) {
            // ignore
        }
    }

    @Test
    public void testInitialState() {
        assertEquals(0, learningService.getTotalFeedbackCount());
        assertTrue(learningService.getLearnedPairCount() >= 0);
    }

    @Test
    public void testProcessPositiveFeedback() {
        FeedbackEvent event = new FeedbackEvent("人", "入", true);

        double beforeSimilarity = learningService.getSimilarity("人", "入");

        learningService.processFeedback(event);

        assertEquals(1, learningService.getTotalFeedbackCount());

        SimilarityLearningService.FeedbackStats stats = learningService.getFeedbackStats("人入");
        assertNotNull(stats);
        assertEquals(1, stats.positiveCount.get());
        assertEquals(0, stats.negativeCount.get());
    }

    @Test
    public void testProcessNegativeFeedback() {
        FeedbackEvent event = new FeedbackEvent("人", "入", false);

        learningService.processFeedback(event);

        SimilarityLearningService.FeedbackStats stats = learningService.getFeedbackStats("人入");
        assertNotNull(stats);
        assertEquals(0, stats.positiveCount.get());
        assertEquals(1, stats.negativeCount.get());
    }

    @Test
    public void testMultipleFeedbacks() {
        for (int i = 0; i < 10; i++) {
            learningService.processFeedback(new FeedbackEvent("末", "未", true));
        }
        for (int i = 0; i < 3; i++) {
            learningService.processFeedback(new FeedbackEvent("末", "未", false));
        }

        assertEquals(13, learningService.getTotalFeedbackCount());

        SimilarityLearningService.FeedbackStats stats = learningService.getFeedbackStats("末未");
        assertNotNull(stats);
        assertEquals(10, stats.positiveCount.get());
        assertEquals(3, stats.negativeCount.get());
    }

    @Test
    public void testInvalidFeedback() {
        learningService.processFeedback(null);
        learningService.processFeedback(new FeedbackEvent());
        learningService.processFeedback(new FeedbackEvent("", "", true));

        assertEquals(0, learningService.getTotalFeedbackCount());
    }

    @Test
    public void testBidirectionalSimilarity() {
        learningService.processFeedback(new FeedbackEvent("人", "入", true));

        Double sim1 = learningService.getDynamicUserDefineData().get("人", "入");
        Double sim2 = learningService.getDynamicUserDefineData().get("入", "人");

        assertNotNull(sim1);
        assertNotNull(sim2);
        assertEquals(sim1, sim2, 0.0001);
    }

    @Test
    public void testFilePersistence() {
        learningService.processFeedback(new FeedbackEvent("人", "入", true));
        learningService.processFeedback(new FeedbackEvent("末", "未", false));

        FilePersistenceService persistence = new FilePersistenceService(TEST_PERSISTENCE_FILE);
        persistence.save(learningService);

        File file = new File(TEST_PERSISTENCE_FILE);
        assertTrue("Persistence file should exist", file.exists());

        SimilarityLearningService newService = new SimilarityLearningService();
        boolean loaded = persistence.load(newService);
        assertTrue("Should load data from file", loaded);

        Double sim = newService.getDynamicUserDefineData().get("人", "入");
        assertNotNull("Should have loaded similarity for 人-入", sim);
    }

    @Test
    public void testSimilarityValueRange() {
        for (int i = 0; i < 100; i++) {
            learningService.processFeedback(new FeedbackEvent("人", "入", true));
        }

        Double sim = learningService.getDynamicUserDefineData().get("人", "入");
        assertNotNull(sim);
        assertTrue("Similarity should be >= 0", sim >= 0.0);
        assertTrue("Similarity should be <= 1", sim <= 1.0);
    }

    @Test
    public void testFeedbackStats() {
        for (int i = 0; i < 7; i++) {
            learningService.processFeedback(new FeedbackEvent("大", "太", true));
        }
        for (int i = 0; i < 3; i++) {
            learningService.processFeedback(new FeedbackEvent("大", "太", false));
        }

        SimilarityLearningService.FeedbackStats stats = learningService.getFeedbackStats("大太");
        assertNotNull(stats);
        assertEquals(10, stats.getTotalCount());
        assertEquals(0.7, stats.getPositiveRatio(), 0.001);
    }

}
