package com.antos.netswitch;

/** One short-lived operation. Only the adapter can manipulate an Android view. */
public final class SwitchRun {
    public static final String NR = "NR only", AUTO = "NR/LTE", TOGGLE = "@toggle";
    public enum Step { PHONE, PHONE_LIST, MODE, MODE_LIST, VERIFY, DONE }
    public Step step = Step.PHONE;
    public String target, original;
    public boolean verified;
    public String message = "Opening Phone information";
    private final long deadline;
    private long phaseStart, firstMatch = -1;
    private int reads;

    public interface Screen {
        boolean testing();
        boolean enterRadio();
        boolean radio();
        String phone();
        boolean openPhone();
        boolean openMode();
        String mode();
        boolean pick(String exactValue);
        boolean list();
        boolean scanList();
        void reveal(boolean phone);
    }

    public SwitchRun(String target, long now) {
        this.target = target;
        deadline = now + 45000;
        phaseStart = now;
    }
    public static String preflight(boolean available, boolean busy) {
        if (busy) return "A switch is already running.";
        return available ? null : "Enable NetSwitch in Accessibility settings first.";
    }
    public void stop(String reason) {
        if (step != Step.DONE) {
            step = Step.DONE;
            message = reason;
        }
    }
    private void advance(Step next, String status, long now) {
        step = next;
        message = status;
        phaseStart = now;
    }
    public void tick(Screen screen, long now) {
        if (step == Step.DONE) return;
        if (now >= deadline) { stop("Switch timed out. The preference is unverified."); return; }
        if (now - phaseStart > 14000) {
            switch (step) {
                case PHONE -> stop("Phone information or the Phone 0 selector is unavailable.");
                case MODE -> stop("The preferred network dropdown is inaccessible.");
                case PHONE_LIST, MODE_LIST -> stop("The selector did not expose the exact requested option.");
                case VERIFY -> stop("Phone information did not confirm the requested preference.");
                default -> { }
            }
            return;
        }
        switch (step) {
            case PHONE -> {
                if (screen.testing()) { screen.enterRadio(); return; }
                if (!screen.radio()) return;
                String value = screen.phone();
                if ("Phone 0".equals(value)) advance(Step.MODE, "Reading the Phone 0 preference", now);
                else if (value != null && value.matches("Phone [0-9]+") && screen.openPhone())
                    advance(Step.PHONE_LIST, "Selecting Phone 0", now);
                else screen.reveal(true);
            }
            case PHONE_LIST, MODE_LIST -> {
                if (!screen.list()) return;
                boolean phone = step == Step.PHONE_LIST;
                if (screen.pick(phone ? "Phone 0" : target)) {
                    if (phone) advance(Step.PHONE, "Checking the SIM selector", now);
                    else advance(Step.VERIFY, "Reading back the selected preference", now);
                } else if (!screen.scanList()) stop("Exact option missing: " + (phone ? "Phone 0" : target));
            }
            case MODE -> {
                if (!screen.radio()) return;
                String slot = screen.phone();
                if (slot != null && !"Phone 0".equals(slot)) { stop("The selected phone changed."); return; }
                String value = screen.mode();
                if (value == null) { screen.reveal(false); return; }
                if (original == null) {
                    original = value;
                    if (TOGGLE.equals(target)) target = NR.equals(value) ? AUTO : NR;
                } else if (!original.equals(value)) { stop("The starting preference changed."); return; }
                if (target.equals(value)) advance(Step.VERIFY, "Confirming the active preference", now);
                else if (screen.openMode()) advance(Step.MODE_LIST, "Finding " + target, now);
            }
            case VERIFY -> {
                if (!screen.radio() || screen.list()) { reads = 0; return; }
                String slot = screen.phone();
                if (slot != null && !"Phone 0".equals(slot)) { stop("The selected phone changed."); return; }
                if (!target.equals(screen.mode())) { reads = 0; return; }
                if (reads++ == 0) firstMatch = now;
                if (reads >= 2 && now - firstMatch >= 950) {
                    verified = true;
                    stop(target.equals(original) ? "Already active: " + target : "Verified on Phone 0: " + target);
                }
            }
            default -> { }
        }
    }
}
