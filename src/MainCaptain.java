import ui.ValetPulseCaptainGUI;

/**
 * ValetPulse Captain Application — Administration & Security Portal
 * 
 * Entry point for parking operators and security captains.
 * Monitors live logged-in drivers, automatically erases session info
 * upon departure, handles 2-hr timed SMS warnings, 2-step OTP, and police dispatch.
 */
public class MainCaptain {
    public static void main(String[] args) {
        ValetPulseCaptainGUI.launch();
    }
}
