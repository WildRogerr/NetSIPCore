/**
* NetSIP
*
* Java library for controlling the NetSIPCore SIP engine.
*
* Copyright (c) 2026 WildRogerr
*
* Licensed under the MIT License.
* See LICENSE file in the project root for more information.
*/

package org.netsip;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.InputStream;
import java.io.ByteArrayOutputStream;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.PosixFilePermissions;
import java.nio.file.Path;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.net.Socket;
import java.net.InetSocketAddress;
import java.net.SocketTimeoutException;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;



public class SIPManager {

    public Map<String, Object> clients = new ConcurrentHashMap<>();
    private Process sipcoreProcess;
    private boolean startManager = true;
    private String sipCoreHost = "127.0.0.1";
    private int sipCorePort = 4890;
    private BlockingQueue<Map<String, Object>> socketQueue =
    new LinkedBlockingQueue<>();
    private Map<String, CompletableFuture<Void>> regEvents =
    new ConcurrentHashMap<>();
    public boolean lastRegistrationState = false;
    private Socket sipCoreSocket;

    
    public SIPManager() {
        String os = System.getProperty("os.name").toLowerCase();
        String arch = System.getProperty("os.arch").toLowerCase();

        String binaryResource;

        if (os.contains("win") && (arch.equals("amd64") || arch.equals("x86_64"))) {
            binaryResource = "/org/netsip/native/windows-x86_64/NetSIPCore.exe";

        } else if (os.contains("linux") && (arch.equals("amd64") || arch.equals("x86_64"))) {
            binaryResource = "/org/netsip/native/linux-x86_64/NetSIPCore";

        } else {
            throw new UnsupportedOperationException(
                "Unsupported platform: " + os + " " + arch
            );
        }

        Path sipcoreBinary = extractBinary(binaryResource, os);

        ProcessBuilder processBuilder = new ProcessBuilder(
            sipcoreBinary.toString()
        );
        processBuilder.redirectErrorStream(true);

        try {
            sipcoreProcess = processBuilder.start();
        } catch (IOException e) {
            throw new IllegalStateException("Cannot start NetSIPCore process", e);
        }

        Thread outputReader = new Thread(
            this::readSipcoreOutput,
            "netsipcore-output-reader"
        );

        outputReader.setDaemon(true);
        outputReader.start();

        try {
            Thread.sleep(1000);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("SIPManager initialization interrupted", e);
        }

        if (!sipcoreProcess.isAlive()) {
            throw new IllegalStateException(
                "NetSIPCore process terminated during initialization"
            );
        }

        Thread tcpThread = new Thread(
            this::tcpThread,
            "netsip-tcp-thread"
        );

        tcpThread.setDaemon(true);
        tcpThread.start();

    }


    private Path extractBinary(String resource, String os) {
        try (InputStream input = SIPManager.class.getResourceAsStream(resource)) {

            if (input == null) {
                throw new IllegalStateException(
                    "NetSIPCore binary not found in SDK resources: " + resource
                );
            }

            String filename = os.contains("win")
                ? "NetSIPCore.exe"
                : "NetSIPCore";

            Path binaryPath = Files.createTempFile(
                "netsipcore-",
                "-" + filename
            );

            Files.copy(input, binaryPath, StandardCopyOption.REPLACE_EXISTING);

            if (os.contains("linux")) {
                Files.setPosixFilePermissions(
                    binaryPath,
                    PosixFilePermissions.fromString("rwxr-xr-x")
                );
            }

            return binaryPath;

        } catch (IOException e) {
            throw new IllegalStateException("Cannot extract NetSIPCore binary", e);
        }
    }


    private void readSipcoreOutput() {
        try {
            BufferedReader reader = new BufferedReader(
                new InputStreamReader(
                    sipcoreProcess.getInputStream(),
                    StandardCharsets.UTF_8
                )
            );

            String line;

            while ((line = reader.readLine()) != null) {
                line = line.trim();

                if (line.isEmpty()) {
                    continue;
                }

                System.out.println("[SIPCORE] " + line);
            }

        } catch (IOException e) {
            e.printStackTrace();
        }
    }


    public void subscriberRegistration(
        String server,
        String number,
        String password,
        String proxy,
        String authUsername,
        boolean waitForRegistration
    ) {
        lastRegistrationState = false;

        subscriberDisconnect(number);

        CompletableFuture<Void> event = new CompletableFuture<>();
        regEvents.put(number, event);

        String auth = (authUsername == null || authUsername.isEmpty())
            ? number : authUsername;

        Map<String, Object> registrationData = new HashMap<>();
        registrationData.put("server", server);
        registrationData.put("proxy", proxy == null ? "" : proxy);
        registrationData.put("username", number);
        registrationData.put("auth_username", auth);
        registrationData.put("password", password);
        registrationData.put("command", "registration");

        Map<String, Object> client = new ConcurrentHashMap<>();
        client.put("server", server);
        client.put("proxy", proxy == null ? "" : proxy);
        client.put("username", number);
        client.put("auth_username", auth);
        client.put("audio_state", "stop");
        client.put("media_state", "inactive");
        client.put("current_state", "registering");
        client.put("command", "registration");

        clients.put(number, client);
        sendJson(registrationData);

        if (waitForRegistration) {
            try {
                event.get(10, TimeUnit.SECONDS);

            } catch (TimeoutException e) {
                System.out.println(number + ": Registration timeout");

                regEvents.remove(number, event);
                clients.remove(number);

                lastRegistrationState = false;
                return;

            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();

                regEvents.remove(number, event);
                clients.remove(number);

                throw new IllegalStateException(
                    "Registration interrupted for " + number, e
                );

            } catch (java.util.concurrent.ExecutionException e) {
                throw new IllegalStateException(
                    "Registration failed for " + number, e
                );
            }
        }

        regEvents.remove(number, event);
        lastRegistrationState = true;
    }


    @SuppressWarnings("unchecked")
    public void subscriberDisconnect(String username) {
        Object clientObject = clients.get(username);
        if (!(clientObject instanceof Map)) {
            return;
        }
        Map<String, Object> client = (Map<String, Object>) clientObject;
        lastRegistrationState = false;
        client.put("command", "disconnect");
        sendJson(client);
        clients.remove(username);
    }


    @SuppressWarnings("unchecked")
    public void call(String number, String calling_number) {
        Object clientObject = clients.get(number);
        if (!(clientObject instanceof Map)) {
            return;
        }
        Map<String, Object> client = (Map<String, Object>) clientObject;
        client.put("command", "call");
        client.put("remote", calling_number);
        sendJson(client);
    }


    @SuppressWarnings("unchecked")
    public void answer(String number) {
        Object clientObject = clients.get(number);
        if (!(clientObject instanceof Map)) {
            return;
        }
        Map<String, Object> client = (Map<String, Object>) clientObject;
        client.put("command", "answer");
        sendJson(client);
    }


    @SuppressWarnings("unchecked")
    public void hangUp(String number) {
        Object clientObject = clients.get(number);
        if (!(clientObject instanceof Map)) {
            return;
        }
        Map<String, Object> client = (Map<String, Object>) clientObject;
        client.put("command", "hangup");
        sendJson(client);
    }


    public void deviceOff() {
        Map<String, Object> data = new HashMap<>();
        data.put("command", "device_off");
        sendJson(data);
    }


    public void deviceOn() {
        Map<String, Object> data = new HashMap<>();
        data.put("command", "device_on");
        sendJson(data);
    }


    @SuppressWarnings("unchecked")
    public void mute(String number) {
        Object clientObject = clients.get(number);

        if (!(clientObject instanceof Map)) {
            return;
        }
        Map<String, Object> client = (Map<String, Object>) clientObject;
        client.put("command", "mute");
        client.put("device", "speaker");
        sendJson(client);
    }


    @SuppressWarnings("unchecked")
    public void unmute(String number) {
        Object clientObject = clients.get(number);

        if (!(clientObject instanceof Map)) {
            return;
        }
        Map<String, Object> client = (Map<String, Object>) clientObject;
        client.put("command", "unmute");
        client.put("device", "speaker");
        sendJson(client);
    }


    @SuppressWarnings("unchecked")
    public void micOff(String number) {
        Object clientObject = clients.get(number);

        if (!(clientObject instanceof Map)) {
            return;
        }
        Map<String, Object> client = (Map<String, Object>) clientObject;
        client.put("command", "mute");
        client.put("device", "microphone");
        sendJson(client);
    }


    @SuppressWarnings("unchecked")
    public void micOn(String number) {
        Object clientObject = clients.get(number);

        if (!(clientObject instanceof Map)) {
            return;
        }
        Map<String, Object> client = (Map<String, Object>) clientObject;
        client.put("command", "unmute");
        client.put("device", "microphone");
        sendJson(client);
    }


    @SuppressWarnings("unchecked")
    public void sendAudio(String number, String wavefile) {
        Object clientObject = clients.get(number);

        if (!(clientObject instanceof Map)) {
            return;
        }
        Map<String, Object> client = (Map<String, Object>) clientObject;
        client.put("command", "send_audio");
        client.put("audio_path", wavefile);
        client.put("audio_state", "play");
        sendJson(client);
    }


    private void tcpThread() {
        ByteArrayOutputStream recvBuffer = new ByteArrayOutputStream();

        while (startManager) {
            try {
                if (sipCoreSocket == null || sipCoreSocket.isClosed()) {
                    sipCoreSocket = new Socket();

                    System.out.println("Connecting...");

                    sipCoreSocket.connect(
                        new InetSocketAddress(sipCoreHost, sipCorePort),
                        5000
                    );

                    sipCoreSocket.setSoTimeout(500);

                    recvBuffer.reset();

                    System.out.println("TCP connected");
                }

                // RECEIVE

                byte[] buffer = new byte[4096];

                try {
                    int bytesRead = sipCoreSocket
                        .getInputStream()
                        .read(buffer);

                    if (bytesRead == -1) {
                        throw new IOException("Disconnected");
                    }

                    for (int i = 0; i < bytesRead; i++) {
                        if (buffer[i] == '\n') {
                            String msg = new String(recvBuffer.toByteArray(), StandardCharsets.UTF_8);
                            recvBuffer.reset();

                            if (!msg.trim().isEmpty()) {
                                processReceivedMessage(msg);
                            }
                        } else {
                            recvBuffer.write(buffer[i]);
                        }
                    }

                } catch (SocketTimeoutException e) {}

                // SEND

                Map<String, Object> data = socketQueue.poll();

                if (data != null) {
                    String msg = serializeJson(data) + "\n";

                    sipCoreSocket.getOutputStream().write(
                        msg.getBytes(StandardCharsets.UTF_8)
                    );

                    sipCoreSocket.getOutputStream().flush();

                    if ("destroy".equals(data.get("command"))) {
                        startManager = false;
                    }
                }

            } catch (Exception e) {
                System.out.println("TCP ERROR: " + e);

                try {
                    if (sipCoreSocket != null) {
                        sipCoreSocket.close();
                    }
                } catch (IOException ignored) {
                }

                sipCoreSocket = null;
                recvBuffer.reset();

                try {
                    Thread.sleep(1000);
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                    break;
                }
            }
        }
    }

    // SEND METHODS

    private String serializeJson(Map<String, Object> data) {
        StringBuilder json = new StringBuilder();

        json.append("{");

        boolean first = true;

        for (Map.Entry<String, Object> entry : data.entrySet()) {

            if (!first) {
                json.append(",");
            }

            first = false;

            appendJsonString(json, entry.getKey());
            json.append(":");

            Object value = entry.getValue();

            if (value == null) {
                json.append("null");

            } else if (value instanceof String) {
                appendJsonString(json, (String) value);

            } else if (value instanceof Number || value instanceof Boolean) {
                if (value instanceof Double) {
                    double number = (Double) value;

                    if (Double.isNaN(number) || Double.isInfinite(number)) {
                        throw new IllegalArgumentException("Invalid JSON number: " + number);
                    }
                }

                if (value instanceof Float) {
                    float number = (Float) value;

                    if (Float.isNaN(number) || Float.isInfinite(number)) {
                        throw new IllegalArgumentException("Invalid JSON number: " + number);
                    }
                }

                json.append(value);

            } else {
                throw new IllegalArgumentException(
                    "Unsupported JSON value type: " + value.getClass().getName()
                );
            }
        }

        json.append("}");

        return json.toString();
    }


    private void appendJsonString(StringBuilder json, String value) {
        json.append("\"");

        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);

            switch (c) {
                case '"':
                    json.append("\\\"");
                    break;

                case '\\':
                    json.append("\\\\");
                    break;

                case '\b':
                    json.append("\\b");
                    break;

                case '\f':
                    json.append("\\f");
                    break;

                case '\n':
                    json.append("\\n");
                    break;

                case '\r':
                    json.append("\\r");
                    break;

                case '\t':
                    json.append("\\t");
                    break;

                default:
                    if (c < 0x20) {
                        json.append(String.format("\\u%04x", (int) c));
                    } else {
                        json.append(c);
                    }
            }
        }

        json.append("\"");
    }

    public void sendJson(Map<String, Object> json) {
        socketQueue.offer(new HashMap<>(json));
    }

    // RECIEVE METHODS

    private Map<String, Object> parseJsonObject(String json) {
        int[] pos = {0};

        skipWhitespace(json, pos);
        expectChar(json, pos, '{');

        Map<String, Object> result = new HashMap<>();

        skipWhitespace(json, pos);

        if (pos[0] < json.length() && json.charAt(pos[0]) == '}') {
            pos[0]++;
            return result;
        }

        while (true) {
            skipWhitespace(json, pos);

            String key = parseJsonString(json, pos);

            skipWhitespace(json, pos);
            expectChar(json, pos, ':');

            skipWhitespace(json, pos);

            Object value = parseJsonValue(json, pos);
            result.put(key, value);

            skipWhitespace(json, pos);

            if (pos[0] >= json.length()) {
                throw new IllegalArgumentException("Unexpected end of JSON");
            }

            char c = json.charAt(pos[0]++);

            if (c == '}') {
                break;
            }

            if (c != ',') {
                throw new IllegalArgumentException("Expected ',' or '}'");
            }
        }

        skipWhitespace(json, pos);

        if (pos[0] != json.length()) {
            throw new IllegalArgumentException("Unexpected data after JSON object");
        }

        return result;
    }


    private void skipWhitespace(String json, int[] pos) {
        while (pos[0] < json.length() &&
            Character.isWhitespace(json.charAt(pos[0]))) {
            pos[0]++;
        }
    }


    private void expectChar(String json, int[] pos, char expected) {
        if (pos[0] >= json.length() ||
            json.charAt(pos[0]) != expected) {
            throw new IllegalArgumentException(
                "Expected character: " + expected
            );
        }

        pos[0]++;
    }


    private String parseJsonString(String json, int[] pos) {
        expectChar(json, pos, '"');

        StringBuilder result = new StringBuilder();

        while (pos[0] < json.length()) {
            char c = json.charAt(pos[0]++);

            if (c == '"') {
                return result.toString();
            }

            if (c == '\\') {
                if (pos[0] >= json.length()) {
                    throw new IllegalArgumentException("Invalid escape sequence");
                }

                char escaped = json.charAt(pos[0]++);

                switch (escaped) {
                    case '"': result.append('"'); break;
                    case '\\': result.append('\\'); break;
                    case '/': result.append('/'); break;
                    case 'b': result.append('\b'); break;
                    case 'f': result.append('\f'); break;
                    case 'n': result.append('\n'); break;
                    case 'r': result.append('\r'); break;
                    case 't': result.append('\t'); break;

                    case 'u':
                        if (pos[0] + 4 > json.length()) {
                            throw new IllegalArgumentException("Invalid Unicode escape");
                        }

                        String hex = json.substring(pos[0], pos[0] + 4);

                        try {
                            result.append((char) Integer.parseInt(hex, 16));
                        } catch (NumberFormatException e) {
                            throw new IllegalArgumentException("Invalid Unicode escape");
                        }

                        pos[0] += 4;
                        break;

                    default:
                        throw new IllegalArgumentException("Invalid escape sequence");
                }

            } else {
                if (c < 0x20) {
                    throw new IllegalArgumentException("Invalid control character");
                }

                result.append(c);
            }
        }

        throw new IllegalArgumentException("Unterminated JSON string");
    }


    private Object parseJsonValue(String json, int[] pos) {
        char c = json.charAt(pos[0]);

        if (c == '"') {
            return parseJsonString(json, pos);
        }

        if (json.startsWith("true", pos[0])) {
            pos[0] += 4;
            return true;
        }

        if (json.startsWith("false", pos[0])) {
            pos[0] += 5;
            return false;
        }

        if (json.startsWith("null", pos[0])) {
            pos[0] += 4;
            return null;
        }

        int start = pos[0];

        while (pos[0] < json.length()) {
            c = json.charAt(pos[0]);

            if (c == ',' || c == '}' || Character.isWhitespace(c)) {
                break;
            }

            pos[0]++;
        }

        String number = json.substring(start, pos[0]);

        if (!number.matches("-?(0|[1-9][0-9]*)(\\.[0-9]+)?([eE][+-]?[0-9]+)?")) {
            throw new IllegalArgumentException("Invalid JSON value: " + number);
        }

        try {
            if (number.contains(".") ||
                number.contains("e") ||
                number.contains("E")) {
                return Double.valueOf(number);
            }

            return Long.valueOf(number);

        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Invalid JSON number: " + number);
        }
    }


    @SuppressWarnings("unchecked")
    private void processReceivedMessage(String msg) {
        Map<String, Object> dataJson = parseJsonObject(msg);

        Object usernameValue = dataJson.get("username");

        if (!(usernameValue instanceof String)) {
            return;
        }

        String username = (String) usernameValue;

        String state = getJsonString(dataJson, "state", "");
        String mediaState = getJsonString(dataJson, "media_state", "");
        String remoteNumber = getJsonString(dataJson, "remote", "");
        String audioState = getJsonString(dataJson, "audio_state", "stop");

        Object clientObject = clients.get(username);

        if (!(clientObject instanceof Map)) {
            return;
        }

        Map<String, Object> client = (Map<String, Object>) clientObject;

        String currentState = getJsonString(
            client,
            "current_state",
            ""
        );

        if (state.equals("registered") &&
            (
                currentState.equals("confirmed") ||
                currentState.equals("streaming") ||
                currentState.equals("incoming") ||
                currentState.equals("ringing")
            )) {

            client.put("audio_state", audioState);
            client.put("media_state", mediaState);

        } else {
            client.put("current_state", state);
            client.put("media_state", mediaState);
            client.put("remote_number", remoteNumber);
            client.put("audio_state", audioState);
        }

        if (state.equals("registered")) {
            CompletableFuture<Void> event = regEvents.get(username);

            if (event != null) {
                event.complete(null);
            }
        }
    }


    public String getJsonString(
        Map<String, Object> data,
        String key,
        String defaultValue
    ) {
        Object value = data.get(key);

        return value instanceof String
            ? (String) value
            : defaultValue;
    }

    // CLOSE

    public void close() {
        Map<String, Object> data = new HashMap<>();
        data.put("command", "destroy");
        sendJson(data);
        if (sipcoreProcess != null) {
            try {
                sipcoreProcess.waitFor();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }

            sipcoreProcess = null;
        }
    }

}