package mchorse.bbs_mod.audio;

/** CPU-only coverage for waveform envelope ranges used by the audio editor. */
public final class WaveformEnvelopeTest
{
    public static void main(String[] args)
    {
        run("non-power-of-two tree and block edges", WaveformEnvelopeTest::blockEdges);
        run("stereo samples contribute to peak and mean", WaveformEnvelopeTest::stereo);
        run("clipped and empty ranges", WaveformEnvelopeTest::clippedRanges);
        run("reject unsupported sample formats", WaveformEnvelopeTest::invalidFormat);
    }

    private static void blockEdges()
    {
        byte[] pcm = new byte[130 * 2];

        for (int frame = 0; frame < 130; frame++)
        {
            short value = switch (frame)
            {
                case 63 -> Short.MIN_VALUE;
                case 64 -> 16384;
                case 65 -> -8192;
                default -> (short) ((frame % 17 - 8) * 1024);
            };

            put(pcm, frame, 0, 1, value);
        }

        Wave wave = new Wave(1, 1, 1000, 16, pcm);
        WaveformEnvelope envelope = new WaveformEnvelope(wave);
        WaveformEnvelope.Range range = new WaveformEnvelope.Range();

        envelope.sample(0, 0.130, range);
        near(range.maximum, 1F, "whole-wave maximum");
        near(range.average, absoluteMean(pcm, 1, 0, 130), "whole-wave mean");

        envelope.sample(0.063, 0.066, range);
        near(range.maximum, 1F, "partial-edge maximum");
        near(range.average, (1F + 0.5F + 0.25F) / 3F, "partial-edge mean");

        envelope.sample(0.064, 0.128, range);
        near(range.maximum, maxAbs(pcm, 1, 64, 128), "complete-tree-block maximum");
        near(range.average, absoluteMean(pcm, 1, 64, 128), "complete-tree-block mean");

        envelope.sample(0.127, 0.130, range);
        near(range.maximum, maxAbs(pcm, 1, 127, 130), "tail-block maximum");
        near(range.average, absoluteMean(pcm, 1, 127, 130), "tail-block mean");
    }

    private static void stereo()
    {
        byte[] pcm = new byte[4 * 2];
        put(pcm, 0, 0, 2, Short.MIN_VALUE);
        put(pcm, 0, 1, 2, (short) 16384);
        put(pcm, 1, 0, 2, (short) 0);
        put(pcm, 1, 1, 2, (short) -8192);

        WaveformEnvelope envelope = new WaveformEnvelope(new Wave(1, 2, 1000, 16, pcm));
        WaveformEnvelope.Range range = new WaveformEnvelope.Range();
        envelope.sample(0, 0.002, range);

        near(range.maximum, 1F, "stereo peak");
        near(range.average, 0.4375F, "stereo absolute mean over samples and channels");
    }

    private static void clippedRanges()
    {
        byte[] pcm = new byte[4];
        put(pcm, 0, 0, 1, (short) 16384);
        put(pcm, 1, 0, 1, (short) -8192);
        WaveformEnvelope envelope = new WaveformEnvelope(new Wave(1, 1, 1000, 16, pcm));
        WaveformEnvelope.Range range = new WaveformEnvelope.Range();

        envelope.sample(-0.01, 0.001, range);
        near(range.maximum, 0.5F, "negative start clips to frame zero");
        near(range.average, 0.5F, "negative-start mean");

        envelope.sample(1, 2, range);
        near(range.maximum, 0F, "range after audio maximum");
        near(range.average, 0F, "range after audio mean");

        envelope.sample(0.001, 0.001, range);
        near(range.maximum, 0F, "zero-width maximum");
        near(range.average, 0F, "zero-width mean");
    }

    private static void invalidFormat()
    {
        expectIllegal(() -> new WaveformEnvelope(new Wave(1, 1, 1000, 8, new byte[2])));
        expectIllegal(() -> new WaveformEnvelope(new Wave(1, 0, 1000, 16, new byte[2])));
        expectIllegal(() -> new WaveformEnvelope(new Wave(1, 1, 0, 16, new byte[2])));
    }

    private static void put(byte[] pcm, int frame, int channel, int channels, short value)
    {
        int offset = (frame * channels + channel) * 2;
        pcm[offset] = (byte) value;
        pcm[offset + 1] = (byte) (value >>> 8);
    }

    private static float maxAbs(byte[] pcm, int channels, int from, int to)
    {
        float max = 0F;

        for (int frame = from; frame < to; frame++)
        {
            for (int channel = 0; channel < channels; channel++)
            {
                int offset = (frame * channels + channel) * 2;
                short sample = (short) ((pcm[offset] & 0xff) | (pcm[offset + 1] << 8));
                max = Math.max(max, Math.abs(sample) / 32768F);
            }
        }

        return max;
    }

    private static float absoluteMean(byte[] pcm, int channels, int from, int to)
    {
        double sum = 0;

        for (int frame = from; frame < to; frame++)
        {
            for (int channel = 0; channel < channels; channel++)
            {
                int offset = (frame * channels + channel) * 2;
                short sample = (short) ((pcm[offset] & 0xff) | (pcm[offset + 1] << 8));
                sum += Math.abs(sample) / 32768D;
            }
        }

        return (float) (sum / ((to - from) * channels));
    }

    private static void near(float actual, float expected, String what)
    {
        if (Math.abs(actual - expected) > 0.00001F)
        {
            throw new AssertionError(what + ": expected " + expected + ", got " + actual);
        }
    }

    private static void expectIllegal(Runnable operation)
    {
        try
        {
            operation.run();
        }
        catch (IllegalArgumentException expected)
        {
            return;
        }

        throw new AssertionError("invalid waveform input was accepted");
    }

    private static void run(String name, Runnable test)
    {
        test.run();
        System.out.println("PASS: " + name);
    }
}
