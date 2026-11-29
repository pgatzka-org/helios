package io.github.pgatzka.helios;


import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ApplicationTest {

    @Test
    void testHelloWorld() {
        Application application = new Application();
        assertEquals("Hello World!", application.helloWorld());
    }

}