// Versions are pinned on purpose (PRD §8.2): every machine resolves the same build.
val zioVersion = "2.1.27"
val zioHttpVersion = "3.12.0"
val flywayVersion = "13.13.0"

ThisBuild / scalaVersion := "3.10.1"
ThisBuild / organization := "tokenscope"
ThisBuild / version := "0.1.0-SNAPSHOT"

ThisBuild / scalacOptions ++= Seq(
  "-deprecation",
  "-feature",
  "-unchecked",
  "-Wunused:all",
  "-Wvalue-discard"
)

lazy val commonTestSettings = Seq(
  libraryDependencies ++= Seq(
    "dev.zio" %% "zio-test" % zioVersion % Test,
    "dev.zio" %% "zio-test-sbt" % zioVersion % Test
  ),
  testFrameworks += new TestFramework("zio.test.sbt.ZTestFramework")
)

// Main application: domain, application, infrastructure and API layers.
// `sbt test` runs here and must never require Docker or PostgreSQL.
lazy val root = project
  .in(file("."))
  .settings(
    name := "tokenscope",
    libraryDependencies ++= Seq(
      "dev.zio" %% "zio" % zioVersion,
      "dev.zio" %% "zio-http" % zioHttpVersion,
      "dev.zio" %% "zio-streams" % zioVersion,
      "dev.zio" %% "zio-json" % "1.1.0",
      "org.postgresql" % "postgresql" % "42.7.15",
      "com.zaxxer" % "HikariCP" % "7.1.0",
      "org.flywaydb" % "flyway-core" % flywayVersion,
      "org.flywaydb" % "flyway-database-postgresql" % flywayVersion
    ),
    commonTestSettings,
    assembly / mainClass := Some("tokenscope.Main"),
    assembly / assemblyJarName := "tokenscope.jar",
    assembly / assemblyMergeStrategy := {
      // Flyway and JDBC discover their providers from the combined service descriptors.
      case PathList("META-INF", "services", _ @_*) => MergeStrategy.concat
      case PathList("META-INF", _ @_*)             => MergeStrategy.discard
      // The executable runs on the classpath, so dependency module descriptors do not apply.
      case "module-info.class" => MergeStrategy.discard
      case "reference.conf"    => MergeStrategy.concat
      case path                => (assembly / assemblyMergeStrategy).value(path)
    },
    // Forked run so that Ctrl+C stops the server cleanly without killing sbt.
    run / fork := true,
    run / connectInput := true
  )

// Integration tests against a real PostgreSQL instance (Testcontainers).
// Kept separate so that `sbt test` stays Docker-free: run with `sbt it/test`.
lazy val it = project
  .in(file("integration-tests"))
  .dependsOn(root % "compile->compile;test->test")
  .settings(
    name := "tokenscope-it",
    publish / skip := true,
    libraryDependencies += "com.dimafeng" %% "testcontainers-scala-postgresql" % "0.44.1" % Test,
    commonTestSettings
  )
