package tests.mcp

import scala.meta.internal.metals.mcp.Client
import scala.meta.internal.metals.mcp.VSCodeEditor

import tests.BaseSuite

class McpClientInitSuite extends BaseSuite {
  test("all-clients-initialized-editor-first") {
    // the editor object must be touched before `Client.allClients`
    val firstEditor = VSCodeEditor
    val clients = Client.allClients
    assert(clients.forall(_ != null), s"null client in $clients")
    assert(clients.contains(firstEditor), s"missing VSCodeEditor in $clients")
    assert(clients.flatMap(_.names).nonEmpty)
  }
}
