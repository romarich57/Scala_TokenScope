package tokenscope.domain.ingest

import zio.json.*
import LogMetadata.*

/** What a Codex session has told so far: the current model and directory (from `turn_context`) and
  * the cumulative total of the last accepted `token_count` event.
  */
final case class CodexParseState(
    model: Option[String] = None,
    cwd: Option[String] = None,
    lastTotal: Long = 0L
)

/** Reads a Codex session log (`~/.codex/sessions/YYYY/MM/DD/rollout-*.jsonl`) line by line. Unlike
  * Claude Code lines, a Codex line needs the context of earlier lines, so the parser is a pure step
  * function used in a fold over the file.
  */
object CodexLogParser:
  private final case class Context(model: Option[String], cwd: Option[String]) derives JsonDecoder
  private final case class Turn(payload: Context) derives JsonDecoder
  private final case class EventKind(payload: EventType) derives JsonDecoder
  private final case class Total(@jsonField("total_tokens") tokens: Long) derives JsonDecoder
  private final case class Usage(
      @jsonField("input_tokens") input: Long,
      @jsonField("output_tokens") output: Long,
      @jsonField("cached_input_tokens") cached: Option[Long],
      @jsonField("cache_write_input_tokens") write: Option[Long]
  ) derives JsonDecoder
  private final case class Counts(
      @jsonField("total_token_usage") total: Total,
      @jsonField("last_token_usage") last: Option[Usage]
  ) derives JsonDecoder
  private final case class Payload(info: Option[Counts]) derives JsonDecoder
  private final case class TokenEvent(payload: Payload, timestamp: Option[String])
      derives JsonDecoder

  def step(
      state: CodexParseState,
      line: String,
      sessionId: String
  ): (CodexParseState, Either[ParseError, Option[ImportedUsage]]) =
    val result = decode[EventType](line).flatMap {
      case EventType("turn_context") => context(state, line)
      case EventType("event_msg")    =>
        decode[EventKind](line).flatMap {
          case EventKind(EventType("token_count")) =>
            decode[TokenEvent](line).flatMap(usage(state, _, sessionId))
          case _ => Right((state, None))
        }
      case _ => Right((state, None))
    }
    result.fold(error => (state, Left(error)), (next, imported) => (next, Right(imported)))

  private def context(
      state: CodexParseState,
      line: String
  ): Either[ParseError, (CodexParseState, Option[ImportedUsage])] =
    decode[Turn](line).flatMap { turn =>
      for
        identifier <- turn.payload.model.fold(
          Right(state.model): Either[ParseError, Option[String]]
        )(model(_).map(Some(_)))
        cwd <- turn.payload.cwd.fold(Right(state.cwd): Either[ParseError, Option[String]])(
          path(_).map(Some(_))
        )
      yield (state.copy(model = identifier, cwd = cwd), None)
    }

  private def usage(
      state: CodexParseState,
      event: TokenEvent,
      sessionId: String
  ): Either[ParseError, (CodexParseState, Option[ImportedUsage])] =
    event.payload.info match
      case None                                    => Right((state, None))
      case Some(counts) if counts.total.tokens < 0 => Left(ParseError.InvalidTokens)
      // Codex can repeat a `token_count` event without a new call: only an increase of the
      // cumulative total means a new call.
      case Some(counts) if counts.total.tokens <= state.lastTotal => Right((state, None))
      case Some(counts)                                           =>
        for
          identifier <- state.model.toRight(ParseError.MissingContext)
          cwd <- state.cwd.toRight(ParseError.MissingContext)
          rawAt <- required(event.timestamp)
          at <- timestamp(rawAt)
          last <- required(counts.last)
          tokens <- TokenNormalizer.openAI(
            last.input,
            last.output,
            last.cached.getOrElse(0L),
            last.write.getOrElse(0L)
          )
        yield
          val total = counts.total.tokens
          val entry = ImportedUsage(
            ImportTool.Codex,
            s"codex:$sessionId:$rawAt:$total",
            identifier,
            cwd,
            tokens,
            false,
            at
          )
          // An invalid line must not advance the last accepted cumulative counter.
          (state.copy(lastTotal = total), Some(entry))
