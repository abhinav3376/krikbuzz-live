
package com.krikbuzz.live.commentary.service;

import com.krikbuzz.live.match.dto.BallResponse;
import org.springframework.stereotype.Component;

@Component
public class FallbackCommentaryGenerator {

    public String generate(BallResponse ball) {

        String batter = ball.batter() == null
                ? "The batter"
                : ball.batter();

        String bowler = ball.bowler() == null
                ? "The bowler"
                : ball.bowler();

        String description;

        if (ball.isWicket()) {

            String dismissed = ball.dismissedPlayer() == null
                    ? batter
                    : ball.dismissedPlayer();

            description = "Wicket! " + dismissed
                    + " is dismissed.";

        } else {

            description = switch (ball.extraType()) {

                case "WIDE" ->
                        "Wide from " + bowler + ". "
                                + runs(ball.extraRuns())
                                + " added as extras.";

                case "NO_BALL" ->
                        "No-ball from " + bowler + ". "
                                + runs(ball.totalRuns())
                                + " added to the total.";

                case "BYE" ->
                        runs(ball.extraRuns())
                                + " added as byes.";

                case "LEG_BYE" ->
                        runs(ball.extraRuns())
                                + " added as leg byes.";

                default -> switch (ball.batterRuns()) {

                    case 0 ->
                            "Dot ball! " + bowler
                                    + " keeps " + batter
                                    + " scoreless.";

                    case 1 ->
                            batter + " takes a single.";

                    case 2 ->
                            batter + " collects two runs.";

                    case 3 ->
                            batter + " collects three runs.";

                    case 4 ->
                            "Four runs for " + batter + "!";

                    case 6 ->
                            "Six runs for " + batter + "!";

                    default ->
                            batter + " scores "
                                    + runs(ball.batterRuns()) + ".";
                };
            };
        }

        return description
                + " Score: "
                + ball.scoreAfter()
                + "/"
                + ball.wicketsAfter()
                + " ("
                + ball.overs()
                + " overs).";
    }

    private String runs(int count) {

        return count + (count == 1 ? " run" : " runs");
    }
}
