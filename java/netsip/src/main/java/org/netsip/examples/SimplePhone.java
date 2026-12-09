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



public class SimplePhone {

    private boolean regState = false;
    private boolean microphone = true;
    private boolean speaker = true;
    private boolean conversation = false;
    private boolean answerCall = false;
    private boolean autospeak = false;
    public Map<String, Object> subscriber = new HashMap<>();
    SIPManager caller = new SIPManager();
    Scanner scanner = new Scanner(System.in);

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
            System.out.println("---------------------------");
            System.out.println("  6) Mute/Unmute");
            System.out.println("  7) Microphone Off/On");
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
                this.hangup();
                System.out.println();
            }
            else if (menuNumber.equals("6")) {
                System.out.println();
                this.sendAudio();
                System.out.println();
            }
            else if (menuNumber.equals("7")) {
                System.out.println();
                this.speakerOffOn();
                System.out.println();
            }
            else if (menuNumber.equals("0")) {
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

    }


    public void disconnect() {

    }


    public void makeCall() {

    }


    public void answer() {

    }


    public void hangup() {

    }


    public void sendAudio() {

    }


    public void speakerOffOn() {

    }
    
}