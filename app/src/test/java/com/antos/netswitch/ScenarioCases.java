package com.antos.netswitch;

public final class ScenarioCases {
    static final String NR = SwitchRun.NR, AUTO = SwitchRun.AUTO;
    static final class Phone implements SwitchRun.Screen {
        String mode, slot = "Phone 0";
        boolean radio = true, menu, canOpen = true, option = true, applies = true, phoneMenu;
        int selections;
        Phone(String value) { mode = value; }
        public boolean testing() { return false; }
        public boolean enterRadio() { return false; }
        public boolean radio() { return radio && !menu; }
        public String phone() { return slot; }
        public boolean openPhone() { phoneMenu = true; menu = true; return true; }
        public boolean openMode() { menu = canOpen; return menu; }
        public String mode() { return mode; }
        public boolean list() { return menu; }
        public boolean pick(String target) {
            if (!option || !menu) return false;
            menu = false;
            if (phoneMenu) { slot = target; phoneMenu = false; }
            else { selections++; if (applies) mode = target; }
            return true;
        }
        public boolean scanList() { return false; }
        public void reveal(boolean phone) { }
    }
    static void check(boolean condition) { if (!condition) throw new AssertionError(); }
    static SwitchRun solve(Phone phone, String target) {
        SwitchRun run = new SwitchRun(target, 0);
        for (int t = 0; t <= 48000 && run.step != SwitchRun.Step.DONE; t += 400) run.tick(phone, t);
        return run;
    }
    static void all() {
        Phone p = new Phone(AUTO);
        check(solve(p, NR).verified && p.mode.equals(NR));
        check(solve(p, AUTO).verified && p.mode.equals(AUTO));
        int n = p.selections;
        check(solve(p, AUTO).verified && p.selections == n);
        check(SwitchRun.preflight(false, false).contains("Enable"));
        check(SwitchRun.preflight(true, true).contains("already"));
        p.radio = false;
        check(solve(p, NR).message.contains("unavailable"));
        p.radio = true; p.canOpen = false;
        check(solve(p, NR).message.contains("inaccessible"));
        p.canOpen = true; p.option = false;
        check(solve(p, NR).message.contains("Exact option missing"));
        p = new Phone(AUTO);
        SwitchRun timeout = new SwitchRun(NR, 0);
        timeout.tick(p, 45000);
        check(!timeout.verified && timeout.message.contains("timed out") && p.selections == 0);
        SwitchRun first = solve(p, NR);
        check(first.verified && solve(p, first.original).verified && p.mode.equals(AUTO));
        p.applies = false;
        check(!solve(p, NR).verified);
        p.applies = true; p.slot = "Phone 1";
        check(solve(p, SwitchRun.TOGGLE).verified && p.slot.equals("Phone 0") && p.mode.equals(NR));
        SwitchRun cancelled = new SwitchRun(AUTO, 0);
        cancelled.tick(p, 0); cancelled.stop("Cancelled"); cancelled.tick(p, 1000);
        check(!cancelled.verified && p.mode.equals(NR));
    }
    public static void main(String[] args) { all(); System.out.println("All switch-controller scenarios passed"); }
}
