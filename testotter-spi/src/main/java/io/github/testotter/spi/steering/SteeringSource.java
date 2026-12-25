package io.github.testotter.spi.steering;

import io.github.testotter.spi.TestotterExtension;
import java.util.List;

/** Loads steering rule-set documents (LLD §23.5). */
public interface SteeringSource extends TestotterExtension {

  /**
   * Returns the layer the loaded documents enter resolution at.
   *
   * @return the layer; {@link SteeringLayer#PACK} by default
   */
  default SteeringLayer layer() {
    return SteeringLayer.PACK;
  }

  /**
   * Loads the documents.
   *
   * @param context the loading context
   * @return the rule-set documents, markdown with front matter as in LLD §7.1
   */
  List<RuleSetDocument> load(SteeringSourceContext context);
}
