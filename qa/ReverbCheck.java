import code.name.monkey.retromusic.service.ReflectionNetwork;
import code.name.monkey.retromusic.service.VinylResampler;
import java.nio.*;
import java.nio.file.*;

class ReverbCheck {
    private static ByteBuffer pcm(int frames) {
        return ByteBuffer.allocate(frames * 4).order(ByteOrder.LITTLE_ENDIAN);
    }

    static long impulse(int rate, float size) {
        ByteBuffer input = pcm(rate * 6), output = pcm(rate * 6);
        input.putShort(rate * 4, (short) 24000);
        new ReflectionNetwork(rate, 2).process(input, output, 0.6f, size);
        output.flip();
        long early = 0, middle = 0, late = 0, spread = 0;
        for (int i = -rate; i < rate * 5; i++) {
            int left = output.getShort(), right = output.getShort();
            if (i > 0 && i < rate * 25 / 1000 && (left != 0 || right != 0))
                throw new AssertionError("Early reflection");
            if (i > 0 && i < rate) {
                early += Math.abs(left);
                spread += Math.abs(left - right);
            }
            if (i >= rate && i < 2 * rate) middle += Math.abs(right);
            if (i >= 4 * rate) late += Math.abs(left);
        }
        if (spread == 0 || early == 0 || late > early / 100) throw new AssertionError("Room decay");
        return middle;
    }

    public static void main(String[] args) throws Exception {
        for (int rate : new int[]{44100, 48000, 96000}) {
            if (impulse(rate, .85f) <= impulse(rate, .55f)) throw new AssertionError("Room size");
            var input = pcm(32768);
            for (int i = -32768; i < 32768; i++) input.putShort((short)i);
            var output = pcm(32768);
            new ReflectionNetwork(rate, 2).process(input.flip(), output, 0f, .7f);
            if (!output.flip().equals(input.rewind())) throw new AssertionError("Dry mix");
            System.out.printf("%d Hz stereo, room and dry OK%n", rate);
        }
        if (args.length == 0) return;
        byte[] source = Files.readAllBytes(Path.of(args[0]));
        for (float speed : new float[]{0.8f, 1.2f}) {
            ByteBuffer input = ByteBuffer.wrap(source, 44, source.length - 44).order(ByteOrder.LITTLE_ENDIAN);
            var converter = new VinylResampler(speed, 2);
            var temp = pcm(converter.capacity(input.remaining())/4);
            converter.push(input, temp);
            converter.finish(temp);
            var output = pcm(temp.position()/4);
            new ReflectionNetwork(44100, 2).process(temp.flip(), output, speed < 1 ? .3f : 0f, .7f);
            Files.write(Path.of(args[0]+speed+".pcm"), output.array());
        }
    }
}
