/**
* SimplePhone example using NetSIP
*
* Copyright (C) 2026 WildRogerr
*
* This file is part of NetSIP.
*
* This example demonstrates how to use the NetSIP Java library.
*
* Features:
* - SIP registration
* - Make and receive calls
* - RTP audio playback
* - Speaker control
* - Microphone control
* - Automatic conversation mode
*
*/

package org.netsip.examples;
import org.netsip.SIPManager;
import java.util.HashMap;
import java.util.Map;
import java.util.Scanner;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.nio.file.Path;
import java.nio.file.Paths;



public class SimplePhone {

    SIPManager caller = new SIPManager();
    private boolean regState = false;
    private boolean microphone = true;
    private boolean speaker = true;
    private boolean conversation = false;
    private boolean answerCall = false;
    public Map<String, Object> subscriber = new HashMap<>();
    Scanner scanner = new Scanner(System.in);
    private final ExecutorService executor =
    Executors.newFixedThreadPool(3);

    public static void main(String[] args) {
        SimplePhone phone = new SimplePhone();
        phone.menu();
    }

    public void menu() {
        while (true) {

            String menuNumber;
            System.out.println();
            System.out.println();
            System.out.println("  Simple Phone Menu");
            System.out.println("---------------------------");
            System.out.println("  1) Registration");
            System.out.println("  2) Disconnect");
            System.out.println("  3) Make Call");
            System.out.println("  4) Answer");
            System.out.println("  5) Hang Up");
            System.out.println("  6) Stream an audio file");
            System.out.println("---------------------------");
            System.out.println("  7) Mute/Unmute");
            System.out.println("  8) Microphone Off/On");
            System.out.println("  0) Exit");
            System.out.println("---------------------------");
            System.out.print("  Enter number: ");
            menuNumber = scanner.nextLine();
            
            if (menuNumber.equals("1")) {
                System.out.println();
                this.registration();
                System.out.println();
            } 
            else if (menuNumber.equals("2")) {
                System.out.println();
                this.disconnect();
                System.out.println();
            }
            else if (menuNumber.equals("3")) {
                System.out.println();
                this.makeCall();
                System.out.println();
            }
            else if (menuNumber.equals("4")) {
                System.out.println();
                this.answer();
                System.out.println();
            }
            else if (menuNumber.equals("5")) {
                System.out.println();
                this.hangUp();
                System.out.println();
            }
            else if (menuNumber.equals("6")) {
                System.out.println();
                this.streamAudio();
                System.out.println();
            }
            else if (menuNumber.equals("7")) {
                System.out.println();
                this.speakerOffOn();
                System.out.println();
            }
            else if (menuNumber.equals("8")) {
                System.out.println();
                this.micOffOn();
                System.out.println();
            }
            else if (menuNumber.equals("0")) {
                executor.shutdownNow();
                caller.close();
                try {
                    Thread.sleep(1000);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
                return;
            }
        }
    }


    public void registration() {
        if (regState) {
            System.out.println("Subscriber registered!");
            return;
        }

        System.out.println();
        System.out.print("Enter server: ");
        String server = scanner.nextLine();
        System.out.print("Enter proxy server or skip: ");
        String proxy = scanner.nextLine();
        System.out.print("Enter number: ");
        String login = scanner.nextLine();
        System.out.print("Enter username or skip: ");
        String username = scanner.nextLine();
        System.out.print("Enter password: ");
        String password = scanner.nextLine();

        subscriber.put("server", server);
        subscriber.put("proxy", proxy);
        subscriber.put("login", login);
        subscriber.put("username", username);
        subscriber.put("password", password);

        caller.subscriberRegistration(server,login,password,proxy,username,true);

        if (caller.lastRegistrationState) {
            regState = true;
            System.out.print("Subscriber registered.");
            executor.submit(this::ringingIndicator);
            executor.submit(this::answerIndicator);
            executor.submit(this::hangupIndicator);
        }
        else {
            System.out.print("Registration failed.");
        }
    }


    public void disconnect() {
        if (!regState) {
            System.out.println("Subscriber disconnected.");
            return;
        }
        String login = (String) subscriber.get("login");
        caller.subscriberDisconnect(login);
        regState = false;
        microphone = true;
        speaker = true;
        conversation = false;
        answerCall = false;
    }


    public void makeCall() {
        if (!regState) {
            System.out.println("Subscriber not registered.");
            return;
        }
        if (!conversation) {
            System.out.print("Enter called number: ");
            String number = scanner.nextLine();
            String login = (String) subscriber.get("login");
            String message = String.format("Calling to %s", number);
            System.out.println(message);
            caller.call(login, number);
        }
    }


    public void answer() {
        if (!regState) {
            System.out.println("Subscriber not registered.");
            return;
        }
        if (!answerCall) {
            String login = (String) subscriber.get("login");
            caller.answer(login);
        }
    }


    public void hangUp() {
        if (!regState) {
            System.out.println("Subscriber not registered.");
            return;
        }
        if (conversation) {
            String login = (String) subscriber.get("login");
            caller.hangUp(login);
        }
    }


    public void streamAudio() {
        if (!regState) {
            System.out.println("Subscriber not registered.");
            return;
        }
        if (conversation) {
            System.out.print("Enter path to wav file: ");
            Path wavFile = Paths.get(scanner.nextLine())
                .toAbsolutePath()
                .normalize();
            String login = (String) subscriber.get("login");
            caller.sendAudio(login, wavFile.toString());
        } else {
            System.out.println("Conversation not found.");
        }
    }


    public void speakerOffOn() {
        if (!regState) {
            System.out.println("Subscriber not registered.");
            return;
        }
        String login = (String) subscriber.get("login");
        if (speaker) {
            caller.mute(login);
            speaker = false;
            System.out.print("Speaker Off");
        } else {
            caller.unmute(login);
            speaker = true;
            System.out.print("Speaker On");
        }
    }


    public void micOffOn() {
        if (!regState) {
            System.out.println("Subscriber not registered.");
            return;
        }
        String login = (String) subscriber.get("login");
        if (microphone) {
            caller.micOff(login);
            microphone = false;
            System.out.print("Microphone Off");
            
        } else {
            caller.micOn(login);
            microphone = true;
            System.out.print("Microphone On");
        }
    }

    @SuppressWarnings("unchecked")
    public void ringingIndicator() {

        while (regState) {

            String number = (String) subscriber.get("login");
            boolean checkClient = caller.clients.containsKey(number);

            if (checkClient) {
                Object clientObject = caller.clients.get(number);
                Map<String, Object> client = (Map<String, Object>) clientObject;
                String currentState = caller.getJsonString(
                    client,
                    "current_state",
                    ""
                );
                if (currentState.equals("incoming") || currentState.equals("ringing")) {
                    String remote = caller.getJsonString(
                        client,
                        "remote_number",
                        ""
                    );
                    String message = String.format("Ringing from %s", remote);
                    System.out.println(message);
                }
            }
            try {
                Thread.sleep(300);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return;
            }
        }
    }


    @SuppressWarnings("unchecked")
    public void answerIndicator() {
        while (regState) {

            if (!answerCall) {

                String number = (String) subscriber.get("login");
                boolean checkClient = caller.clients.containsKey(number);

                if (checkClient) {
                    Object clientObject = caller.clients.get(number);
                    Map<String, Object> client = (Map<String, Object>) clientObject;
                    String currentState = caller.getJsonString(
                        client,
                        "current_state",
                        ""
                    );

                    if (currentState.equals("confirmed")) {
                        String remote = caller.getJsonString(
                            client,
                            "remote_number",
                            ""
                        );
                        String message = String.format("Answer %s", remote);
                        System.out.println(message);
                        conversation = true;
                        answerCall = true;
                    }
                }
            }
            try {
                Thread.sleep(300);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return;
            }
        }
    }


    @SuppressWarnings("unchecked")
    public void hangupIndicator() {
        while (regState) {

            if (conversation) {
                String number = (String) subscriber.get("login");
                boolean checkClient = caller.clients.containsKey(number);

                if (checkClient) {
                    Object clientObject = caller.clients.get(number);
                    Map<String, Object> client = (Map<String, Object>) clientObject;
                    String currentState = caller.getJsonString(
                        client,
                        "current_state",
                        ""
                    );
                    
                    if (currentState.equals("disconnected")) {
                        String remote = caller.getJsonString(
                            client,
                            "remote_number",
                            ""
                        );
                        String message = String.format("Hang Up %s", remote);
                        System.out.println(message);
                        conversation = false;
                        answerCall = false;
                    }
                }
            }
            try {
                Thread.sleep(300);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return;
            }
        }
    }
}