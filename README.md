# NetSIPCore

Cross-platform SIP engine based on **PJSUA2** with a TCP JSON API and official Python, Java and Go SDKs.

**Current version:** `1.1.5`

**Supported platforms:**
- Windows x64
- Linux x64

NetSIPCore is designed for developers who need a programmable SIP engine that can be easily integrated into automation systems, testing environments, desktop applications, or custom VoIP software.

---

## Features

- Multiple SIP account registration
- Multiple simultaneous calls
- Incoming and outgoing calls
- RTP WAV audio playback
- Automatic conversation mode
- Speaker mute / unmute
- Microphone mute / unmute
- TCP JSON API
- Official Python SDK
- Official Java SDK
- Official Go SDK
- Windows support
- Linux support

---

## Architecture

```text
                    Application
                         │
          ┌──────────────┼──────────────┐
          │              │              │
      Python SDK      Java SDK       Go SDK
          │              │              │
          └──────────────┼──────────────┘
                         │
                  TCP JSON API
                         │
                         ▼
                    NetSIPCore
                         │
                         ▼
                      PJSUA2
                         │
                         ▼
                       PJSIP
                         │
                         ▼
                     SIP Server
```

NetSIPCore is completely independent of its official SDKs.

The engine exposes a TCP JSON API, allowing any programming language capable of TCP communication and JSON serialization to control it.

The official SDKs provide convenient language-specific interfaces for working with NetSIPCore.

---

## Repository structure

```text
src/
    NetSIPCore source code

python/
    Official Python SDK

java/
    Official Java SDK

go/
    Official Go SDK

examples/
    Example applications

docs/
    Documentation

LICENSE
README.md
```

---

## Building

Build instructions for NetSIPCore are available in:

```text
docs/BUILD.md
```

---

## Installation

Installation instructions for Windows and Linux are available in:

```text
docs/INSTALL.md
```

---

## Official SDKs

NetSIPCore provides official SDKs for the following programming languages.

### Python SDK

Located in:

```text
python/
```

Import:

```python
from netsip import SIPManager
```

See `python/examples/` for usage examples.

### Java SDK

Located in:

```text
java/
```

The Java SDK provides a Java interface for controlling NetSIPCore.

See `java/` for usage examples and additional documentation.

### Go SDK

Located in:

```text
go/
```

The Go SDK provides an idiomatic Go interface for controlling NetSIPCore.

See `go/` for usage examples and additional documentation.

---

## TCP JSON API

NetSIPCore is controlled using a newline-delimited JSON protocol over TCP.

Protocol documentation:

```text
docs/JSON.md
```

---

## API Documentation

| Document | Description |
|----------|-------------|
| API.md | Python SDK API |
| JSON.md | TCP JSON protocol |
| ARCHITECTURE.md | Internal architecture |

Language-specific SDK documentation and examples are available in their respective directories.

---

## Documentation

| Document | Description |
|----------|-------------|
| BUILD.md | Building NetSIPCore |
| INSTALL.md | Installation and runtime requirements |
| API.md | Python SDK API |
| JSON.md | TCP JSON protocol |
| ARCHITECTURE.md | Internal architecture |

---

## License

NetSIPCore is distributed under the GNU General Public License version 2.

See the `LICENSE` file for details.