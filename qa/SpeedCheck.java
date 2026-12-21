package androidx.media3.common.audio;

import code.name.monkey.retromusic.service.VinylResampler;
import java.nio.*;

class SpeedCheck {
    static double gain(ShortBuffer data, double frequency) {
        double re = 0, im = 0;
        int n = data.remaining() / 2 - 200;
        for (int i = 100; i < n + 100; i++) {
            double phase = i * 2 * Math.PI * frequency / 48000;
            re += data.get(i * 2) * Math.cos(phase);
            im += data.get(i * 2) * Math.sin(phase);
            if (data.get(i * 2 + 1) != 0) throw new AssertionError("Channel leakage");
        }
        return 20 * Math.log10(Math.hypot(re, im) / (n * 10000));
    }

    public static void main(String[] args) {
        for (float rate : new float[]{0.85f, 1.2f}) {
            for (int hz : new int[]{1000, 12000, 16000, 22000}) {
                ByteBuffer input = ByteBuffer.allocate(48000 * 4);
                for (int i = 0; i < 48000; i++) {
                    input.putShort((short)(20000 * Math.sin(2 * Math.PI * hz * i / 48000)));
                    input.putShort((short)0);
                }
                input.flip();
                Sonic old = new Sonic(48000, 2, rate, rate, 48000);
                old.queueInput(input.asShortBuffer());
                old.queueEndOfStream();
                ShortBuffer before = ShortBuffer.allocate(old.getOutputSize() / 2);
                old.getOutput(before);
                before.flip();
                VinylResampler vinyl = new VinylResampler(rate, 2);
                ByteBuffer output = ByteBuffer.allocate(vinyl.capacity(input.remaining()));
                while (input.hasRemaining()) {
                    input.limit(Math.min(input.position() + 137 * 4, input.capacity()));
                    vinyl.push(input, output);
                    input.limit(input.capacity());
                }
                vinyl.finish(output);
                output.flip();
                if (Math.abs(output.remaining()/4 - 48000.0/rate) > 1) throw new AssertionError("Length");
                double a = gain(before, (double)rate * hz);
                double b = gain(output.asShortBuffer(), (double)rate * hz);
                System.out.printf("%.2fx %d Hz old %.2f dB new %.2f dB%n", rate, hz, a, b);
                if (hz <= 16000 && Math.abs(b) > 0.1) throw new AssertionError("Passband");
                if (hz * rate > 24000 && b > -50) throw new AssertionError("Aliasing");
            }
        }
    }
}
