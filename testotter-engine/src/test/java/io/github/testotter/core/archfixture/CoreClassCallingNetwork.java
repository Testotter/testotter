package io.github.testotter.core.archfixture;

import java.net.http.HttpClient;

/** Test fixture: a class in a core package that depends on an HTTP client, violating D4. */
final class CoreClassCallingNetwork {

  private CoreClassCallingNetwork() {}

  static HttpClient client() {
    return HttpClient.newHttpClient();
  }
}
