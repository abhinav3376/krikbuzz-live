package com.krikbuzz.live.match.controller;

import com.krikbuzz.live.match.dto.SimulationResponse;
import com.krikbuzz.live.match.entity.Ball;
import com.krikbuzz.live.match.service.BallProcessingService;
import com.krikbuzz.live.match.simulator.DeliveryGenerator;

import lombok.RequiredArgsConstructor;

import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/matches")
@RequiredArgsConstructor
public class SimulationController {

    private final DeliveryGenerator deliveryGenerator;

    private final BallProcessingService ballProcessingService;

    @PostMapping("/{matchId}/simulate")
    public SimulationResponse simulate(
            @PathVariable String matchId) {

        Ball ball = ballProcessingService.processDelivery(
                matchId,
                deliveryGenerator.generate()
        );

        return SimulationResponse.from(ball);
    }
}