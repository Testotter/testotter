package io.github.testotter.spi.steering;

/** Resolution layer of loaded steering (LLD §7.2, §23.5). */
public enum SteeringLayer {
  /** Steering packs, resolved first. */
  PACK,
  /** Repository steering ({@code testotter/steering/}). */
  REPO,
  /** Module steering ({@code <module>/testotter/steering/}). */
  MODULE
}
