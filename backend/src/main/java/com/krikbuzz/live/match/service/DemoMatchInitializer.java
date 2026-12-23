package com.krikbuzz.live.match.service;

import lombok.RequiredArgsConstructor;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class DemoMatchInitializer implements ApplicationRunner {

    private final DemoMatchService demoMatchService;

    @Override
    public void run(ApplicationArguments args) {
        demoMatchService.initialize();
    }
}