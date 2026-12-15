package com.example.tavilysearch.pattern;

import static org.junit.jupiter.api.Assertions.assertSame;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
class FacadeSpringIntegrationTest {

    @Autowired
    private Facade facade;

    @Test
    void springBeanIsAvailableThroughSingletonAccessor() {
        assertSame(facade, Facade.getInstance());
    }
}
