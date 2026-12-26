package io.github.testotter.core.coverage;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import org.xml.sax.ErrorHandler;
import org.xml.sax.InputSource;
import org.xml.sax.SAXException;
import org.xml.sax.SAXParseException;

/** Validates Cobertura XML against {@code coverage-04.dtd} from the test resources. */
final class CoberturaDtd {

  private CoberturaDtd() {}

  /** Returns the validation errors and warnings; empty if the document is valid. */
  static List<String> errors(final String xml)
      throws ParserConfigurationException, SAXException, IOException {
    final DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
    factory.setValidating(true);
    final DocumentBuilder builder = factory.newDocumentBuilder();
    final byte[] dtd =
        CoberturaFixture.resource("coverage-04.dtd").getBytes(StandardCharsets.UTF_8);
    builder.setEntityResolver(
        (publicId, systemId) -> new InputSource(new ByteArrayInputStream(dtd)));
    final List<String> errors = new ArrayList<>();
    builder.setErrorHandler(
        new ErrorHandler() {
          @Override
          public void warning(final SAXParseException e) {
            errors.add(e.getMessage());
          }

          @Override
          public void error(final SAXParseException e) {
            errors.add(e.getMessage());
          }

          @Override
          public void fatalError(final SAXParseException e) {
            errors.add(e.getMessage());
          }
        });
    builder.parse(new InputSource(new StringReader(xml)));
    return errors;
  }
}
