package com.krikbuzz.live.match.simulator;

import com.krikbuzz.live.match.entity.ExtraType;
import com.krikbuzz.live.match.scoring.DeliveryOutcome;
import org.springframework.stereotype.Component;

import java.util.concurrent.ThreadLocalRandom;

@Component
public class DeliveryGenerator {

    public DeliveryOutcome generate() {

        int value = ThreadLocalRandom.current().nextInt(100);

        if (value < 27) {
            return new DeliveryOutcome(
                    0, 0, ExtraType.NONE, false);
        }

        if (value < 57) {
            return new DeliveryOutcome(
                    1, 0, ExtraType.NONE, false);
        }

        if (value < 69) {
            return new DeliveryOutcome(
                    2, 0, ExtraType.NONE, false);
        }

        if (value < 71) {
            return new DeliveryOutcome(
                    3, 0, ExtraType.NONE, false);
        }

        if (value < 83) {
            return new DeliveryOutcome(
                    4, 0, ExtraType.NONE, false);
        }

        if (value < 89) {
            return new DeliveryOutcome(
                    6, 0, ExtraType.NONE, false);
        }

        if (value < 94) {
            return new DeliveryOutcome(
                    0, 0, ExtraType.NONE, true);
        }

        if (value < 97) {
            return new DeliveryOutcome(
                    0, 1, ExtraType.WIDE, false);
        }

        if (value < 98) {
            return new DeliveryOutcome(
                    0, 1, ExtraType.NO_BALL, false);
        }

        if (value < 99) {
            return new DeliveryOutcome(
                    0, 1, ExtraType.BYE, false);
        }

        return new DeliveryOutcome(
                0, 1, ExtraType.LEG_BYE, false);
    }
}