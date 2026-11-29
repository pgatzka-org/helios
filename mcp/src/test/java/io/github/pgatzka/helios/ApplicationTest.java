package io.github.pgatzka.helios;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class ApplicationTest {

    @Test
    void testHelloWorld() {
        Application application = new Application();
        assertEquals("Hello World!", application.helloWorld());
    }
}
