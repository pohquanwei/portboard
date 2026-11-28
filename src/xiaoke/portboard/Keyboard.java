package xiaoke.portboard;

final class Keyboard {
    // Unnumbered boot-compatible keyboard. The modifier bitmap, reserved byte
    // and six key slots occupy eight bytes. Five lock LEDs use one output byte.
    static final byte[] DESCRIPTOR = {
        0x05,0x01, 0x09,0x06, (byte)0xa1,0x01,
        0x05,0x07, 0x19,(byte)0xe0, 0x29,(byte)0xe7, 0x15,0, 0x25,1,
        0x75,1, (byte)0x95,8, (byte)0x81,2,
        (byte)0x95,1, 0x75,8, (byte)0x81,1,
        (byte)0x95,5, 0x75,1, 0x05,8, 0x19,1, 0x29,5, (byte)0x91,2,
        (byte)0x95,1, 0x75,3, (byte)0x91,1,
        (byte)0x95,6, 0x75,8, 0x15,0, 0x25,0x65, 0x05,7,
        0x19,0, 0x29,0x65, (byte)0x81,0, (byte)0xc0
    };

    interface Sink { boolean send(byte[] report); }

    static boolean tap(Sink sink, int modifiers, int usage) {
        byte[] down = new byte[8];
        down[0] = (byte) modifiers;
        down[2] = (byte) usage;
        boolean pressed = sink.send(down);
        boolean released = sink.send(new byte[8]);
        return pressed && released;
    }

    static int usage(char key) {
        if (key >= 'a' && key <= 'z') return 4 + key - 'a';
        if (key >= '1' && key <= '9') return 30 + key - '1';
        if (key == '0') return 39;
        if (key == ',') return 54;
        if (key == '.') return 55;
        throw new IllegalArgumentException("Unknown key");
    }
}
