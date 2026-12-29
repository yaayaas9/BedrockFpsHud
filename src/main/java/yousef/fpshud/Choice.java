package yousef.fpshud;

/** What one player wants to see. */
record Choice(boolean on, boolean now, boolean average, boolean low1, boolean low01, boolean right) {
    static final Choice DEFAULT = new Choice(true, true, true, true, true, false);

    boolean nothing() {
        return !now && !average && !low1 && !low01;
    }

    Choice withOn(boolean on) {
        return new Choice(on, now, average, low1, low01, right);
    }

    String write() {
        return (on ? "on" : "off") + " " + bit(now) + bit(average) + bit(low1) + bit(low01) + (right ? " right" : " left");
    }

    static Choice read(String on, String parts, boolean right) {
        if (parts.length() != 4) {
            throw new IllegalArgumentException(parts);
        }
        return new Choice(on.equals("on"), parts.charAt(0) == '1', parts.charAt(1) == '1', parts.charAt(2) == '1', parts.charAt(3) == '1', right);
    }

    private static char bit(boolean value) {
        return value ? '1' : '0';
    }
}
