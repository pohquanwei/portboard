package xiaoke.portboard;
import java.util.*;
public class KeyboardTest {
    public static void main(String[] args) {
        String chars="abcdefghijklmnopqrstuvwxyz1234567890,.";
        int checks=0;
        for(int i=0;i<chars.length();i++) for(int mod=0;mod<16;mod++) {
            int code=i<26 ? 4+i : i<36 ? 30+i-26 : 54+i-36;
            List<byte[]> frames=new ArrayList<>();
            if(!Keyboard.tap(frames::add,mod,Keyboard.usage(chars.charAt(i))) || frames.size()!=2 ||
                !Arrays.equals(frames.get(0),new byte[]{(byte)mod,0,(byte)code,0,0,0,0,0}) ||
                !Arrays.equals(frames.get(1),new byte[8])) throw new AssertionError();
            checks++;
        }
        for(int failAt=1;failAt<=2;failAt++) {
            final int fail=failAt;
            List<byte[]> frames=new ArrayList<>();
            if(Keyboard.tap(data->{frames.add(data);return frames.size()!=fail;},0,4) ||
               frames.size()!=2 || !Arrays.equals(frames.get(1),new byte[8])) throw new AssertionError();
        }
        System.out.println(checks+" modifier/key combinations and 2 send failures passed");
    }
}
