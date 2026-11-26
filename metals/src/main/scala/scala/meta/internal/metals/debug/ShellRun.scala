package scala.meta.internal.metals.debug

import scala.concurrent.ExecutionContext
import scala.concurrent.Future
import scala.util.Properties

import scala.meta.internal.metals.clients.language.MetalsLanguageClient
import scala.meta.internal.process.ProcessOutput
import scala.meta.internal.process.SystemProcess
import scala.meta.io.AbsolutePath

import com.google.gson.JsonElement
import org.eclipse.lsp4j.MessageParams
import org.eclipse.lsp4j.MessageType

/**
 * Runs a main class using the `shellCommand` of its run code lens in a plain
 * subprocess. It's meant for clients that can't start a run session
 * themselves (`metals-run-session-start`), e.g. generic LSP clients.
 * Output is sent to the client as log messages.
 */
object ShellRun {

  def shellCommand(data: JsonElement): Option[String] =
    for {
      json <- Option(data).filter(_.isJsonObject).map(_.getAsJsonObject)
      element <- Option(json.get("shellCommand"))
      if element.isJsonPrimitive
      command = element.getAsString
      if command.nonEmpty
    } yield command

  def run(
      command: String,
      workspace: AbsolutePath,
      client: MetalsLanguageClient,
  )(implicit ec: ExecutionContext): Future[Int] = {
    def log(tpe: MessageType)(line: String): Unit =
      client.logMessage(new MessageParams(tpe, line))
    val shell =
      if (Properties.isWin) List("cmd", "/c", command)
      else List("sh", "-c", command)
    log(MessageType.Info)(s"> $command")
    SystemProcess
      .run(
        shell,
        workspace,
        redirectErrorOutput = false,
        env = Map.empty,
        processOut = Some(ProcessOutput.Lines(log(MessageType.Info))),
        processErr = Some(log(MessageType.Error)),
      )
      .complete
      .map { exitCode =>
        log(MessageType.Info)(s"Process finished with exit code $exitCode")
        exitCode
      }
  }
}
