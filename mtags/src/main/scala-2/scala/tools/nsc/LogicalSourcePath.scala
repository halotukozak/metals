// we need to be in this unholy package in order to access package private classes
// like SourceFileEntryImpl and PackageEntryImpl
package scala.tools.nsc

import java.io.File
import java.net.URL
import java.nio.file.Path
import java.{util => ju}

import scala.jdk.CollectionConverters._
import scala.reflect.io.AbstractFile
import scala.tools.nsc.classpath._
import scala.tools.nsc.reporters.ConsoleReporter
import scala.tools.nsc.reporters.Reporter
import scala.tools.nsc.util.ClassPath

import scala.meta.internal.pc.classpath.LogicalPackagesProvider

/**
 * A ClassPath implementation that can find sources regardless of the directory where they're declared.
 */
class LogicalSourcePath(val dirs: Seq[File], rootPackage: LogicalPackage)
    extends ClassPath {

  // We don't have any classfiles, only source files
  def findClassFile(className: String): Option[AbstractFile] = None
  override def classes(inPackage: PackageName): Seq[ClassFileEntry] = Seq.empty

  override def hasPackage(inPackage: PackageName): Boolean = findPackage(
    inPackage.dottedString
  ).isDefined

  /** Return all packages contained inside `inPackage`. Package entries contain the *full name* of the package. */
  override def packages(inPackage: PackageName): Seq[PackageEntry] = {
    val rawPackage = inPackage.dottedString
    findPackage(rawPackage) match {
      case Some(pkg) => packagesIn(pkg, rawPackage)
      case None => Seq.empty[PackageEntry]
    }
  }

  /** Return all sources contained directly inside `inPackage` */
  override def sources(inPackage: PackageName): Seq[SourceFileEntry] = {
    val rawPackage = inPackage.dottedString
    findPackage(rawPackage) match {
      case Some(pkg) => sourcesIn(pkg)
      case None => Seq.empty[SourceFileEntry]
    }
  }

  private def sourcesIn(pkg: LogicalPackage): Seq[SourceFileEntry] =
    pkg.sources.map(p => SourceFileEntryImpl(AbstractFile.getFile(p)))

  private def packagesIn(pkg: LogicalPackage, prefix: String) = {
    val pre = if (prefix.isEmpty) prefix else s"$prefix."
    pkg.packages.map(p => PackageEntryImpl(pre + p.name))
  }

  /** Allows to get entries for packages and classes merged with sources possibly in one pass. */
  override def list(inPackage: PackageName): ClassPathEntries = {
    val rawPackage = inPackage.dottedString
    val res = findPackage(rawPackage) match {
      case Some(pkg) =>
        ClassPathEntries(packagesIn(pkg, rawPackage), sourcesIn(pkg))
      case None => ClassPathEntries(Seq(), Seq())
    }
    res
  }

  /** Not sure what the purpose of this method really is, it's not called by the compiler */
  override def asURLs: Seq[URL] = dirs.map(_.toURI.toURL)

  override def asClassPathStrings: Seq[String] = Seq()

  override def asSourcePathString: String =
    dirs.map(_.toString).mkString(File.pathSeparator)

  /** Return the package for the given fullName, if any */
  private def findPackage(fullName: String): Option[LogicalPackage] = {
    if (fullName == "") Option(rootPackage)
    else
      fullName.split('.').foldLeft(Option(rootPackage)) { (pkg, name) =>
        pkg.flatMap(_.getPackage(name))
      }
  }

  override def toString: String = rootPackage.prettyPrint()
}

/**
 * Collects the logical packages by parsing the sources with the Scala 2 compiler.
 */
object LogicalPackageCollector {
  def collectLogicalPackages(settings: Settings): LogicalPackage = {
    // scalastyle:off indentation (turning it off because an error is reported otherwise. A likely bug in scalastyle)
    //
    // prepare a minimal settings object having only the sourcepath and classpath (Sbt uses
    // bootclasspath to pass the scala-library sources). Only the scala-library is absolutely
    // necessary (because the parser initializes Scala primitive types from the classpath), but
    // we keep the whole classpath for simplicity
    //
    // scalastyle:on indentation
    val outlineSettings = new Settings(println)
    outlineSettings.usejavacp.value = settings.usejavacp.value
    outlineSettings.classpath.value = settings.classpath.value
    outlineSettings.sourcepath.value = settings.sourcepath.value
    outlineSettings.bootclasspath.value = settings.bootclasspath.value

    val global = new OutlineParseCompiler(
      outlineSettings,
      new ConsoleReporter(outlineSettings)
    )
    // we need to initialize it here, otherwise parsers will blow up
    new global.Run

    global.rootPackage
  }

  class OutlineParseCompiler(currentSettings: Settings, reporter: Reporter)
      extends Global(currentSettings, reporter)
      with LogicalPackagesProvider
}
