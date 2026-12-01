package com.afperdomo.bodegatech.common.logging;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.LoggerContext;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.classic.spi.LoggingEvent;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.boot.ansi.AnsiOutput;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifica el mapa nivel → código ANSI de {@link LevelColorConverter} y que respete el
 * interruptor {@code spring.output.ansi.enabled} de Spring Boot.
 */
class LevelColorConverterTest {

    private static final String RESET = "\033[0;39m";

    private final LevelColorConverter converter = new LevelColorConverter();

    @AfterEach
    void restoreAnsiDetection() {
        AnsiOutput.setEnabled(AnsiOutput.Enabled.DETECT);
    }

    @ParameterizedTest(name = "{0} se pinta con el código {1}")
    @CsvSource({
            "ERROR, 1;91",
            "WARN, 93",
            "INFO, 94",
            "DEBUG, 2",
            "TRACE, 90",
    })
    void pintaCadaNivelConSuCodigoAnsi(String levelName, String code) {
        AnsiOutput.setEnabled(AnsiOutput.Enabled.ALWAYS);
        Level level = Level.toLevel(levelName);

        assertThat(converter.transform(event(level), levelName))
                .isEqualTo("\033[" + code + "m" + levelName + RESET);
    }

    @Test
    void usaElColorPorDefectoCuandoElNivelNoTieneUnoPropio() {
        AnsiOutput.setEnabled(AnsiOutput.Enabled.ALWAYS);

        assertThat(converter.transform(event(Level.OFF), "OFF"))
                .isEqualTo("\033[39mOFF" + RESET);
    }

    @Test
    void noEmiteSecuenciasCuandoAnsiEstaDesactivado() {
        AnsiOutput.setEnabled(AnsiOutput.Enabled.NEVER);

        assertThat(converter.transform(event(Level.ERROR), "ERROR")).isEqualTo("ERROR");
    }

    private ILoggingEvent event(Level level) {
        LoggerContext context = new LoggerContext();
        return new LoggingEvent(LevelColorConverterTest.class.getName(), context.getLogger("test"),
                level, "mensaje", null, null);
    }
}
