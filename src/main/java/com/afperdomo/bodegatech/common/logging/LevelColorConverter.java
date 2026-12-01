package com.afperdomo.bodegatech.common.logging;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.pattern.color.ForegroundCompositeConverterBase;
import org.springframework.boot.ansi.AnsiOutput;
import org.springframework.boot.ansi.AnsiStyle;

import static ch.qos.logback.core.pattern.color.ANSIConstants.BOLD;
import static ch.qos.logback.core.pattern.color.ANSIConstants.DEFAULT_FG;

/**
 * Colorea el nivel del log según su severidad para el patrón de consola de desarrollo.
 *
 * <p>Se registra como {@code %levelColor(...)} en {@code logback-spring.xml}. Frente a
 * {@code %highlight} de Logback aporta dos cosas: un color propio para {@code DEBUG} y
 * {@code TRACE} (que {@code %highlight} deja sin color) y respeto por
 * {@code spring.output.ansi.enabled}, de modo que con ANSI desactivado devuelve el texto
 * sin secuencias de escape.
 *
 * <p>La paleta está pensada para tema oscuro: ERROR rojo brillante en negrita, WARN
 * amarillo, INFO azul, DEBUG gris tenue y TRACE gris apagado.
 */
public class LevelColorConverter extends ForegroundCompositeConverterBase<ILoggingEvent> {

    /** Rojo brillante en negrita: el nivel que debe saltar a la vista. */
    private static final String ERROR_COLOR = BOLD + "91";
    /** Amarillo brillante: distinguible del rojo de ERROR. */
    private static final String WARN_COLOR = "93";
    /** Azul brillante: el flujo normal de la aplicación. */
    private static final String INFO_COLOR = "94";
    /** Gris tenue: diagnóstico que se lee pero no compite con INFO. */
    private static final String DEBUG_COLOR = "2";
    /** Gris apagado: el nivel más bajo, casi ignorable. */
    private static final String TRACE_COLOR = "90";

    @Override
    protected String getForegroundColorCode(ILoggingEvent event) {
        return switch (event.getLevel().toInt()) {
            case Level.ERROR_INT -> ERROR_COLOR;
            case Level.WARN_INT -> WARN_COLOR;
            case Level.INFO_INT -> INFO_COLOR;
            case Level.DEBUG_INT -> DEBUG_COLOR;
            case Level.TRACE_INT -> TRACE_COLOR;
            default -> DEFAULT_FG;
        };
    }

    /**
     * Si Spring Boot tiene ANSI desactivado, devuelve el texto tal cual en lugar de
     * escribir secuencias de escape que no se van a interpretar.
     */
    @Override
    protected String transform(ILoggingEvent event, String in) {
        return AnsiOutput.encode(AnsiStyle.FAINT).isEmpty() ? in : super.transform(event, in);
    }
}
