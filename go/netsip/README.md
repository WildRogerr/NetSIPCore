# NetSIP Go SDK

Go SDK for controlling the NetSIPCore SIP engine.

NetSIP provides a Go interface for building SIP applications using the native NetSIPCore engine.

The SDK provides control over SIP accounts, calls, audio devices and RTP audio playback.

**Latest version:** `1.0.0`

---

# Features

* SIP account registration
* SIP account disconnection
* Incoming and outgoing calls
* Call answering and hang up
* Speaker control
* Microphone control
* WAV audio playback into RTP stream
* SIP client state tracking
* Registration result tracking
* Automatic NetSIPCore binary download
* NetSIPCore console logging

---

# Architecture

The Go SDK acts as a controller for the NetSIPCore native SIP engine.

```text
Go Application
      |
      | JSON over TCP
      |
      v
NetSIPCore
      |
      v
PJSUA2
      |
      v
PJSIP
```

The SDK does not communicate with PJSIP directly.

All SIP operations are performed by NetSIPCore.

---

# Requirements

* Go 1.19+
* SIP server compatible with PJSIP

Supported platforms:

* Windows x64
* Linux x64

The SDK automatically downloads the required NetSIPCore binary on the first launch.

The SDK communicates with NetSIPCore using:

```text
TCP 127.0.0.1:4890
```

---

# Installation

Install the SDK:

```bash
go get github.com/WildRogerr/NetSIPCore/go/netsip
```

Import it into your project:

```go
import "github.com/WildRogerr/NetSIPCore/go/netsip"
```

The required NetSIPCore binary is downloaded automatically and cached locally.

---

# Windows requirements

Windows native binaries require Microsoft Visual C++ Runtime libraries.

Install Microsoft Visual C++ Redistributable 2015-2022:

https://learn.microsoft.com/en-us/cpp/windows/latest-supported-vc-redist

---

# Microphone permissions

Some security software can block microphone access.

If microphone access is unavailable:

1. Add NetSIPCore to trusted applications.
2. Allow microphone access in Windows privacy settings.
3. Restart the application.

Windows:

```text
Settings
 → Privacy & security
 → Microphone
 → Allow desktop apps
```

---

# Quick start

```go
package main

import (
    "fmt"
    "time"

    "github.com/WildRogerr/NetSIPCore/go/netsip"
)

func main() {
    sip, err := netsip.NewSIPManager()
    if err != nil {
        panic(err)
    }

    defer sip.Close()

    sip.SubscriberRegistration(
        "192.168.1.10",
        "1001",
        "password",
        nil,
        nil,
        true,
    )

    if sip.LastRegistrationState.Load() {
        fmt.Println("Registered")

        sip.Call("1001", "1002")

        time.Sleep(10 * time.Second)

        sip.HangUp("1001")
    }
}
```

---

# API

## Create manager

```go
sip, err := netsip.NewSIPManager()
if err != nil {
    panic(err)
}
```

Creates the NetSIPCore process, initializes the SDK and starts communication with the SIP engine.

Close the manager when it is no longer needed:

```go
sip.Close()
```

---

# Registration

## Register SIP account

```go
sip.SubscriberRegistration(
    server,
    number,
    password,
    proxy,
    authUsername,
    waitForRegistration,
)
```

Parameters:

| Parameter | Description |
|---|---|
| `server` | SIP server address |
| `number` | SIP account username |
| `password` | SIP account password |
| `proxy` | Optional SIP proxy (`*string`) |
| `authUsername` | Optional authentication username (`*string`) |
| `waitForRegistration` | Wait for registration confirmation |

Pass `nil` for `proxy` or `authUsername` when they are not required.

Set `waitForRegistration` to `true` to wait for the registration result.

The method waits up to 10 seconds for confirmation.

## Registration result

The latest registration result is available through:

```go
sip.LastRegistrationState.Load()
```

Example:

```go
sip.SubscriberRegistration(
    "192.168.1.10",
    "1001",
    "password",
    nil,
    nil,
    true,
)

if sip.LastRegistrationState.Load() {
    fmt.Println("Registration successful")
} else {
    fmt.Println("Registration failed")
}
```

`LastRegistrationState` is a single shared field for the entire `SIPManager`, not an individual status for each SIP account.

It represents the result of the last completed registration operation. If multiple accounts are registered concurrently, it reflects whichever registration operation updates the field last.

When `waitForRegistration` is `false`, the method does not wait for server confirmation.

## Disconnect account

```go
sip.SubscriberDisconnect("1001")
```

Disconnects the specified SIP account.

---

# Calls

## Make outgoing call

```go
sip.Call("1001", "1002")
```

## Answer incoming call

```go
sip.Answer("1001")
```

## Hang up

```go
sip.HangUp("1001")
```

---

# Audio control

## Audio device

```go
sip.DeviceOff()

sip.DeviceOn()
```

## Speaker

```go
sip.Mute("1001")

sip.Unmute("1001")
```

## Microphone

```go
sip.MicOff("1001")

sip.MicOn("1001")
```

---

# WAV playback

Send WAV audio into an active RTP call:

```go
sip.SendAudio("1001", wavFile)
```

The WAV file path should be absolute.

Example:

```go
wavFile := `C:\Audio\message.wav`

sip.SendAudio("1001", wavFile)
```

Linux example:

```go
wavFile := "/home/user/audio/message.wav"

sip.SendAudio("1001", wavFile)
```

---

# Client state

Registered accounts are available through:

```go
sip.Clients
```

Each account is stored using its SIP username as the map key.

Example:

```go
client := sip.Clients["1001"]

if client != nil {
    fmt.Println(client.CurrentState)
}
```

Available client fields:

```text
Server
Proxy
Username
AuthUsername
AudioState
MediaState
CurrentState
RemoteNumber
Device
AudioPath
```

Possible call states:

```text
registered
incoming
ringing
confirmed
streaming
disconnected
```

---

# Logs

NetSIPCore console output is printed with the `[SIPCORE]` prefix.

Example:

```text
[SIPCORE] ...
[SIPCORE] ...
```

---

# Examples

Example applications are available in the GitHub repository:

```text
examples/
```

The examples demonstrate:

* SIP registration
* Outgoing calls
* Incoming calls
* RTP WAV playback
* Speaker control
* Microphone control

---

# Documentation

Additional documentation is available in the GitHub repository:

```text
docs/
 ├── API.md
 ├── JSON.md
 ├── BUILD.md
 └── ARCHITECTURE.md
```

---

# License

NetSIP Go SDK is licensed under the MIT License.

See `LICENSE` for the full license text.

This package also includes NetSIPCore, a separate executable component licensed under the GNU General Public License v2.0 only (GPL-2.0-only).

The source code of NetSIPCore is available at:

https://github.com/WildRogerr/NetSIPCore