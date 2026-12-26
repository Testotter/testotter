package io.github.testotter.engine.extension;

import io.github.testotter.spi.TestotterExtension;

/**
 * A discovered extension of one SPI.
 *
 * @param spi the SPI it was found for
 * @param extension the instance
 * @param builtIn whether it is built in
 */
record Candidate(Class<?> spi, TestotterExtension extension, boolean builtIn) {}
