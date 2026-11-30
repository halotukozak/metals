package tests

import scala.concurrent.ExecutionContext.Implicits.global
import scala.util.Properties

import scala.meta.internal.metals.ClientCommands
import scala.meta.internal.metals.ServerCommands
import scala.meta.internal.metals.clients.language.NoopLanguageClient
import scala.meta.internal.metals.debug.ShellRun
import scala.meta.io.AbsolutePath

import com.google.gson.JsonParser
import org.eclipse.lsp4j.MessageParams

class ShellRunSuite extends BaseSuite {

  // VS Code fails to start the server when an advertised server command
  // has the same id as a command registered by the client.
  test("no-advertised-client-command-ids") {
    val clientIds = ClientCommands.all.map(_.id).toSet
    assertEquals(ServerCommands.allIds.intersect(clientIds), Set.empty[String])
  }

  test("shell-command-from-data") {
    def command(json: String) =
      ShellRun.shellCommand(JsonParser.parseString(json))
    assertEquals(
      command("""{"shellCommand": "java -version"}"""),
      Some("java -version"),
    )
    assertEquals(command("""{"class": "a.Main"}"""), None)
    assertEquals(command("""{"shellCommand": ""}"""), None)
    assertEquals(ShellRun.shellCommand(null), None)
  }

  test("run-sends-output-to-client") {
    assume(!Properties.isWin, "uses a POSIX shell")
    val messages = List.newBuilder[String]
    val client = new NoopLanguageClient {
      override def logMessage(message: MessageParams): Unit =
        messages.synchronized(messages += message.getMessage)
    }
    ShellRun
      .run(
        "echo hello",
        AbsolutePath(java.nio.file.Files.createTempDirectory("shell-run")),
        client,
      )
      .map { exitCode =>
        assertEquals(exitCode, 0)
        assertEquals(
          messages.result(),
          List("> echo hello", "hello", "Process finished with exit code 0"),
        )
      }
  }
}
