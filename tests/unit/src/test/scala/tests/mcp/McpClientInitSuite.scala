package tests.mcp

import scala.meta.internal.metals.mcp.Client
import scala.meta.internal.metals.mcp.VSCodeEditor

import tests.BaseSuite

/**
 * Regression test for the initialization cycle between the `Client` companion
 * and the editor objects extending `Client`.
 *
 * It touches an editor object before `Client.allClients`, so run this suite in
 * a fresh JVM (e.g. `testOnly tests.mcp.McpClientInitSuite`) to exercise the
 * problematic initialization order.
 */
class McpClientInitSuite extends BaseSuite {
  test("all-clients-initialized-editor-first") {
    // Initializing `VSCodeEditor` first evaluates the default arguments of
    // `Client`, which initializes `object Client` (and `allClients`) while
    // `VSCodeEditor` is still being constructed.
    val firstEditor = VSCodeEditor
    val clients = Client.allClients
    assert(clients.forall(_ != null), s"null client in $clients")
    assert(clients.contains(firstEditor), s"missing VSCodeEditor in $clients")
    assert(clients.flatMap(_.names).nonEmpty)
  }
}
