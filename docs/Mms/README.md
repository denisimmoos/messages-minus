# MMS package

Our own MMS implementation, replacing the vendored `android-smsmms` module and
its `com.google.android.mms.pdu_alt` / `com.android.mms` classes.

Kotlin, in the `:mms` Gradle module, package root
`com.redpantyhose.messages_minus.mms`.

---

## Why

The stack being replaced is a vendored fork of klinker's Apache-2.0 AOSP MMS
implementation, trimmed to the 11 classes one 300-line file uses. It carries
confirmed defects that no amount of testing around it can fix, plus a dead-code
burden and a dependency on `org.apache.http.legacy` declared
`required="false"` — so on a device lacking that optional library, the HTTP path
throws `NoClassDefFoundError`.

The full catalogue, with causes and fixes, is in
[07-anti-patterns.md](07-anti-patterns.md). It is the reason this package exists
and the reason it is shaped as it is.

## Documents

| Document | Covers |
|---|---|
| [02-pdu-wire-format.md](02-pdu-wire-format.md) | **The contract.** WSP primitives, headers, multipart |
| [07-anti-patterns.md](07-anti-patterns.md) | What we fixed, and what would break it again |

The other planned chapters (architecture, provider contract, send and receive
paths, carrier setup, migration, testing) were never written; the code and its
KDoc are the reference for those.

## Layout

| Package | Holds |
|---|---|
| `pdu/` | WSP primitives, headers, PDU parser and composer |
| `smil/` | SMIL build, parse and serialise |
| `fit/` | Fitting attachments to a carrier's size and dimension limits |
| `net/` | Carrier profiles and MMS result codes |
| `spi/` | The interfaces the app implements or calls |
| `store/` | Reading and writing `content://mms` |
| `transport/` | The platform transport (`SmsManager`) |
| `debug/` | Diagnostics for debug builds |

Read 02 before touching `pdu/`. It is the specification the code implements; the
tests pin the parts of it that round-tripping cannot catch.

## Scope

**In scope**

- PDU encode and decode for all nine supported message types
- SMIL generation and parsing
- Persistence against the telephony provider
- Attachment fitting to a carrier's size and dimension limits
- One transport behind an interface: the platform's
  `SmsManager.sendMultimediaMessage` / `downloadMultimediaMessage`. The module
  has no HTTP client and opens no socket, which keeps the app free of the
  `INTERNET` permission. Retry policy lives in the app (`MmsRetry`).

**Not in scope, deliberately**

- **Mbox, Forward, Delete and Cancel PDUs** (message types above 0x88). These are
  stored-only server operations. They parse to null rather than being
  half-supported.
- **DRM.** `android.drm` is deprecated and the stack is absent from Play-enabled
  devices. An OMA DRM part is passed through as opaque bytes.
- **Pre-KitKat behaviour.** minSdk is 29; every older branch is deleted rather
  than maintained.
- **Rewriting the platform's `com.android.mms` service.** It owns the radio
  transaction. We own the bytes.
- **Owning the Telephony provider schema.** We are a client of it.

## Design rules

These are the rules that keep the package coherent. Each exists because breaking
it produced a real bug.

**`pdu/` and `smil/` import nothing from `android.*`.** This is what lets the
whole codec run under plain JUnit with no Robolectric. It is the single most
valuable constraint in the package and the easiest to lose by accident — a
`Uri` in `PduPart` or an `android.util.Log` in the parser silently reintroduces a
test-runner dependency for code that needs none.

**A table's index position is wire format.** The constrained-media table and the
header-field codes are not internal details; renumbering them changes what we put
on the radio. Tests pin positions, not just round-trips.

**The parser returns null. It never throws and never loops.** Its input is
whatever a carrier pushed at us. See the hostile-input table in 02.

**No allocation from an unvalidated length.** Check against the bytes remaining
first. This is the check that stops a hostile push becoming an allocation flood.

**One rule per decision, stated once.** Result codes, retry classification, image
sizing and carrier limits each have exactly one owner. A second implementation is
a second answer waiting to disagree.

**Only the platform transport ships.** A direct-to-MMSC client existed and was
removed: it needed the `INTERNET` permission. The `MmsTransport` seam stays so
tests can run without the platform.

## Testing

```
./gradlew :mms:testDebugUnitTest
```

Plain JUnit 4 across the whole module — no Robolectric, no mockk. Anything
needing Android framework objects is written against an injectable seam.

Coverage that matters most, in order:

1. **Round-trip.** Compose a realistic Send-req, parse it back, assert every
   header and part survives. A codec can be self-consistent and still wrong.
2. **Pinned byte fixtures.** Exact expected octets for small PDUs, which catch
   drift that a round-trip cannot.
3. **The hostile-input table** from 02 §7.
4. **Provider write ordering** — parts before the message row.
5. **Routing and budgets** in the fitter.

Every change to this package ships with a JUnit test here, per the rules in
[AGENTS.md](../../AGENTS.md).
