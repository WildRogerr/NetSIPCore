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
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.PosixFilePermissions;
import java.nio.file.Path;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;



public class SIPManager {

    private Process sipcoreProcess;
    private boolean startManager = true;
    private Map<String, Object> clients = new HashMap<>();
    private Map<String, Object> regEvents = new HashMap<>();
    private String sipCoreHost = "127.0.0.1";
    private int sipCorePort = 4890;
    private BlockingQueue<String> socketQueue = new LinkedBlockingQueue<>();
    private boolean lastRegistrationState = false;

    
    public SIPManager() {
        String os = System.getProperty("os.name").toLowerCase();
        String arch = System.getProperty("os.arch").toLowerCase();

        String binaryResource;

        if (os.contains("win") && (arch.equals("amd64") || arch.equals("x86_64"))) {
            binaryResource = "/org/netsip/native/windows-x86_64/NetSIPCore.exe";

        } else if (os.contains("linux") && (arch.equals("amd64") || arch.equals("x86_64"))) {
            binaryResource = "/org/netsip/native/linux-x86_64/NetSIPCore";

        } else if (os.contains("linux") && (arch.equals("aarch64") || arch.equals("arm64"))) {
            binaryResource = "/org/netsip/native/linux-aarch64/NetSIPCore";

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


    public void subscriberRegistration() {
    }


    public void subscriberDisconnect() {
    }


    public void call() {
    }


    public void answer() {
    }


    public void hangUp() {
    }


    public void deviceOff() {
    }


    public void deviceOn() {
    }


    public void mute() {
    }


    public void unmute() {
    }


    public void micoff() {
    }


    public void micon() {
    }


    public void sendAudio() {
    }


    private void tcpThread() {
    }


    public void sendJson() {
    }


    public void close() {
    }

}