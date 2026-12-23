package com.krikbuzz.live.match.scoring;

import com.krikbuzz.live.match.entity.ExtraType;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ScoringEngineTest {

    private final ScoringEngine engine = new ScoringEngine();

    private ScoringResult firstDelivery(DeliveryOutcome delivery) {
        return engine.calculate(
                0, 0, 0,
                0, 0, 0,
                20, null, delivery
        );
    }

    @Test
    void dotBallShouldConsumeOneLegalDelivery() {
        ScoringResult result = firstDelivery(
                new DeliveryOutcome(0, 0, ExtraType.NONE, false)
        );

        assertEquals(0, result.runs());
        assertEquals(1, result.legalBalls());
        assertEquals("0.1", result.overs());
        assertFalse(result.rotateStrike());
    }

    @Test
    void singleShouldRotateStrike() {
        ScoringResult result = firstDelivery(
                new DeliveryOutcome(1, 0, ExtraType.NONE, false)
        );

        assertEquals(1, result.runs());
        assertTrue(result.rotateStrike());
    }

    @Test
    void doubleShouldNotRotateStrike() {
        ScoringResult result = firstDelivery(
                new DeliveryOutcome(2, 0, ExtraType.NONE, false)
        );

        assertEquals(2, result.runs());
        assertFalse(result.rotateStrike());
    }

    @Test
    void boundaryShouldAddFourRuns() {
        ScoringResult result = firstDelivery(
                new DeliveryOutcome(4, 0, ExtraType.NONE, false)
        );

        assertEquals(4, result.runs());
        assertEquals(4, result.overRuns());
        assertFalse(result.rotateStrike());
    }

    @Test
    void sixShouldAddSixRuns() {
        ScoringResult result = firstDelivery(
                new DeliveryOutcome(6, 0, ExtraType.NONE, false)
        );

        assertEquals(6, result.runs());
        assertEquals(1, result.legalBalls());
    }

    @Test
    void wideShouldNotConsumeLegalDelivery() {
        ScoringResult result = firstDelivery(
                new DeliveryOutcome(0, 1, ExtraType.WIDE, false)
        );

        assertEquals(1, result.runs());
        assertEquals(0, result.legalBalls());
        assertFalse(result.rotateStrike());
    }

    @Test
    void wideWithCompletedRunShouldRotateStrike() {
        ScoringResult result = firstDelivery(
                new DeliveryOutcome(0, 2, ExtraType.WIDE, false)
        );

        assertEquals(2, result.runs());
        assertEquals(0, result.legalBalls());
        assertTrue(result.rotateStrike());
    }

    @Test
    void noBallShouldIncludePenaltyAndBatterRuns() {
        ScoringResult result = firstDelivery(
                new DeliveryOutcome(4, 1, ExtraType.NO_BALL, false)
        );

        assertEquals(5, result.runs());
        assertEquals(0, result.legalBalls());
        assertFalse(result.rotateStrike());
    }

    @Test
    void byeShouldConsumeLegalDelivery() {
        ScoringResult result = firstDelivery(
                new DeliveryOutcome(0, 1, ExtraType.BYE, false)
        );

        assertEquals(1, result.runs());
        assertEquals(1, result.legalBalls());
        assertTrue(result.rotateStrike());
    }

    @Test
    void legByeShouldConsumeLegalDelivery() {
        ScoringResult result = firstDelivery(
                new DeliveryOutcome(0, 2, ExtraType.LEG_BYE, false)
        );

        assertEquals(2, result.runs());
        assertEquals(1, result.legalBalls());
        assertFalse(result.rotateStrike());
    }

    @Test
    void wicketShouldIncreaseWicketCount() {
        ScoringResult result = firstDelivery(
                new DeliveryOutcome(0, 0, ExtraType.NONE, true)
        );

        assertEquals(1, result.wickets());
        assertEquals(1, result.overWickets());
        assertEquals(1, result.legalBalls());
        assertFalse(result.inningsComplete());
    }

    @Test
    void sixthLegalDeliveryShouldCompleteOver() {
        ScoringResult result = engine.calculate(
                10, 0, 5,
                10, 5, 0,
                20, null,
                new DeliveryOutcome(0, 0, ExtraType.NONE, false)
        );

        assertTrue(result.overComplete());
        assertEquals("1.0", result.overs());
        assertTrue(result.rotateStrike());
        assertFalse(result.inningsComplete());
    }

    @Test
    void singleOnLastBallShouldCancelStrikeRotation() {
        ScoringResult result = engine.calculate(
                10, 0, 5,
                10, 5, 0,
                20, null,
                new DeliveryOutcome(1, 0, ExtraType.NONE, false)
        );

        assertTrue(result.overComplete());
        assertFalse(result.rotateStrike());
    }

    @Test
    void wideAfterFiveLegalBallsShouldNotCompleteOver() {
        ScoringResult result = engine.calculate(
                10, 0, 5,
                10, 5, 0,
                20, null,
                new DeliveryOutcome(0, 1, ExtraType.WIDE, false)
        );

        assertEquals(11, result.runs());
        assertEquals(5, result.overLegalBalls());
        assertFalse(result.overComplete());
    }

    @Test
    void tenthWicketShouldCompleteInnings() {
        ScoringResult result = engine.calculate(
                100, 9, 80,
                4, 2, 0,
                20, null,
                new DeliveryOutcome(0, 0, ExtraType.NONE, true)
        );

        assertEquals(10, result.wickets());
        assertTrue(result.inningsComplete());
        assertFalse(result.rotateStrike());
    }

    @Test
    void finalLegalBallShouldCompleteInnings() {
        ScoringResult result = engine.calculate(
                150, 5, 119,
                8, 5, 0,
                20, null,
                new DeliveryOutcome(1, 0, ExtraType.NONE, false)
        );

        assertEquals(120, result.legalBalls());
        assertEquals("20.0", result.overs());
        assertTrue(result.overComplete());
        assertTrue(result.inningsComplete());
    }

    @Test
    void reachingTargetShouldCompleteChase() {
        ScoringResult result = engine.calculate(
                149, 4, 100,
                5, 4, 0,
                20, 150,
                new DeliveryOutcome(1, 0, ExtraType.NONE, false)
        );

        assertEquals(150, result.runs());
        assertTrue(result.targetReached());
        assertTrue(result.inningsComplete());
    }

    @Test
    void wideCanCompleteSuccessfulChase() {
        ScoringResult result = engine.calculate(
                149, 4, 100,
                5, 4, 0,
                20, 150,
                new DeliveryOutcome(0, 1, ExtraType.WIDE, false)
        );

        assertEquals(150, result.runs());
        assertEquals(100, result.legalBalls());
        assertTrue(result.targetReached());
        assertTrue(result.inningsComplete());
    }

    @Test
    void runRateShouldUseLegalBalls() {
        ScoringResult result = engine.calculate(
                20, 0, 9,
                8, 3, 0,
                20, null,
                new DeliveryOutcome(0, 0, ExtraType.NONE, false)
        );

        assertEquals("1.4", result.overs());
        assertEquals(12.0, result.runRate(), 0.0001);
    }

    @Test
    void invalidDeliveriesShouldBeRejected() {
        assertAll(
                () -> assertThrows(
                        IllegalArgumentException.class,
                        () -> new DeliveryOutcome(
                                -1, 0, ExtraType.NONE, false)
                ),
                () -> assertThrows(
                        IllegalArgumentException.class,
                        () -> new DeliveryOutcome(
                                0, 0, ExtraType.WIDE, false)
                ),
                () -> assertThrows(
                        IllegalArgumentException.class,
                        () -> new DeliveryOutcome(
                                2, 1, ExtraType.WIDE, false)
                ),
                () -> assertThrows(
                        IllegalArgumentException.class,
                        () -> new DeliveryOutcome(
                                0, 1, ExtraType.NONE, false)
                ),
                () -> assertThrows(
                        IllegalArgumentException.class,
                        () -> new DeliveryOutcome(
                                2, 1, ExtraType.BYE, false)
                ),
                () -> assertThrows(
                        IllegalArgumentException.class,
                        () -> new DeliveryOutcome(
                                0, 1, ExtraType.NO_BALL, true)
                )
        );
    }
}