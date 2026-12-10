# NetSIP Java SDK

Java SDK for controlling the NetSIPCore SIP engine.

NetSIP provides a Java interface for building SIP applications using the native NetSIPCore engine.

The SDK provides control over SIP accounts, calls, audio devices and RTP audio playback.

**Latest version:** `1.0.0`

**Maven Central:** `io.github.wildrogerr:netsip-java:1.0.0`

---

# Features

- SIP account registration
- SIP account disconnection
- Incoming and outgoing calls
- Call answering and hang up
- Speaker control
- Microphone control
- Audio device control
- WAV audio playback into RTP stream
- Client state tracking

---

# Architecture

The Java SDK acts as a controller for the NetSIPCore native SIP engine.

```text
Java Application
       |
       v
NetSIP Java SDK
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

The SDK automatically starts the native engine and manages communication with it.

---

# Requirements

- Java 8 or newer (64-bit)
- SIP server compatible with PJSIP

The package includes the required NetSIPCore native engine. No separate installation or download of NetSIPCore is required.

The SDK communicates with NetSIPCore using:

```text
TCP 127.0.0.1:4890
```

---

# Supported platforms

- Windows x86_64
- Linux x86_64

The native executable is bundled inside the SDK resources and extracted automatically when `SIPManager` is initialized.

---

# Installation

NetSIP Java SDK is available on Maven Central.

## Maven

Add the following dependency to your `pom.xml`:

```xml
<dependency>
    <groupId>io.github.wildrogerr</groupId>
    <artifactId>netsip-java</artifactId>
    <version>1.0.0</version>
</dependency>
```

## Gradle (Groovy DSL)

Add Maven Central to your repositories and the SDK to your dependencies in `build.gradle`:

```groovy
repositories {
    mavenCentral()
}

dependencies {
    implementation 'io.github.wildrogerr:netsip-java:1.0.0'
}
```

## Gradle (Kotlin DSL)

Add the following to your `build.gradle.kts`:

```kotlin
repositories {
    mavenCentral()
}

dependencies {
    implementation("io.github.wildrogerr:netsip-java:1.0.0")
}
```

---

# Windows requirements

Windows native binaries require Microsoft Visual C++ Runtime libraries.

Install Microsoft Visual C++ Redistributable 2015–2022:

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

After adding the SDK dependency to your project, import `SIPManager`:

```java
import org.netsip.SIPManager;
```

Create an instance and register a SIP account:

```java
import org.netsip.SIPManager;

public class Main {

    public static void main(String[] args) {

        SIPManager sip = new SIPManager();

        sip.subscriberRegistration(
            "192.168.1.10",
            "1001",
            "password",
            null,
            null,
            true
        );

        Object state = sip.clients.get("1001");

        System.out.println("Registration state: " + state);

        sip.close();
    }
}
```

The `SIPManager` constructor automatically starts NetSIPCore and initializes communication.

Call `close()` when the SDK is no longer needed.

---

# API

## Create manager

```java
SIPManager sip = new SIPManager();
```

Creates the NetSIPCore process and initializes communication.

## Close manager

```java
sip.close();
```

Sends the shutdown command to NetSIPCore and waits for the native process to terminate.

---

# Registration

## Register SIP account

```java
sip.subscriberRegistration(
    server,
    number,
    password,
    proxy,
    authUsername,
    waitForRegistration
);
```

Parameters:

| Parameter | Description |
|---|---|
| `server` | SIP server address |
| `number` | SIP account username |
| `password` | SIP account password |
| `proxy` | Optional SIP proxy |
| `authUsername` | Optional authentication username |
| `waitForRegistration` | Wait for registration confirmation |

If `authUsername` is `null` or empty, the account number is used as the authentication username.

If `proxy` is `null`, an empty proxy value is used.

Set `waitForRegistration` to `false` if registration confirmation is not required.

When enabled, the method waits for registration confirmation for up to 10 seconds.

## Disconnect account

```java
sip.subscriberDisconnect("1001");
```

Disconnects the specified SIP account.

---

# Calls

## Make outgoing call

```java
sip.call(
    "1001",
    "1002"
);
```

Initiates an outgoing call from account `1001` to `1002`.

## Answer incoming call

```java
sip.answer("1001");
```

Answers an incoming call.

## Hang up

```java
sip.hangUp("1001");
```

Terminates the active call.

---

# Audio control

## Audio device

Disable and enable audio devices:

```java
sip.deviceOff();

sip.deviceOn();
```

## Speaker

Mute and unmute the speaker:

```java
sip.mute("1001");

sip.unmute("1001");
```

## Microphone

Disable and enable the microphone:

```java
sip.micOff("1001");

sip.micOn("1001");
```

---

# WAV playback

Send WAV audio into an active RTP call:

```java
sip.sendAudio(
    "1001",
    wavFile
);
```

The WAV file path should be absolute.

Example:

```java
import java.nio.file.Paths;

String wavFile = Paths.get(
    "audio/message.wav"
).toAbsolutePath().toString();

sip.sendAudio(
    "1001",
    wavFile
);
```

Windows example:

```java
String wavFile = Paths.get(
    "C:\\Audio\\message.wav"
).toAbsolutePath().toString();

sip.sendAudio(
    "1001",
    wavFile
);
```

---

# Client state

Registered accounts and their current state are available through:

```java
sip.clients
```

Example:

```java
Map<String, Object> client = sip.clients.get("1001");
```

Each client is represented by a map containing fields such as:

```text
server
proxy
username
auth_username
current_state
audio_state
media_state
remote_number
command
```

Possible call states include:

```text
registering
registered
incoming
ringing
confirmed
streaming
disconnected
```

The client map is a `ConcurrentHashMap`, allowing concurrent access from different threads.

---

# Examples

The published JAR includes the `SimplePhone` example application.

`SimplePhone` is a console-based SIP phone demonstrating:

- SIP registration
- Outgoing calls
- Incoming calls
- RTP WAV playback
- Speaker control
- Microphone control

The example is included for testing and demonstration purposes and is not part of the SDK's public API.

## Run SimplePhone

In a Maven project with the NetSIP dependency, add the Maven Exec Plugin:

```xml
<build>
    <plugins>
        <plugin>
            <groupId>org.codehaus.mojo</groupId>
            <artifactId>exec-maven-plugin</artifactId>
            <version>3.5.0</version>
        </plugin>
    </plugins>
</build>
```

Run the example:

```bash
mvn exec:java -Dexec.mainClass=org.netsip.examples.SimplePhone
```

Example source code is also available in the repository.

---

# Building from source

Clone the repository:

```bash
git clone https://github.com/WildRogerr/NetSIPCore.git
```

Navigate to the Java SDK directory:

```bash
cd NetSIPCore/java/netsip
```

Build the project:

```bash
mvn clean package
```

The resulting JAR file will be available in:

```text
target/
```

The generated JAR contains the Java SDK and bundled native engine resources.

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

NetSIP Java SDK is licensed under the MIT License.

See `LICENSE` for the full license text.

This package also includes NetSIPCore, a separate executable component licensed under the GNU General Public License v2.0 only (GPL-2.0-only).

The source code of NetSIPCore is available at:

https://github.com/WildRogerr/NetSIPCore