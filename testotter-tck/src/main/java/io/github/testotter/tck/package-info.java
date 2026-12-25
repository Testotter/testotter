/**
 * Compatibility kits: one abstract JUnit Jupiter contract per extension SPI (LLD §29).
 *
 * <p>An extension project extends the contract for its SPI and returns its extension from {@code
 * extension()}. The contracts compile against {@code junit-jupiter-api} 5.10, so they run on JUnit
 * 5.10+ and 6.x.
 */
package io.github.testotter.tck;
