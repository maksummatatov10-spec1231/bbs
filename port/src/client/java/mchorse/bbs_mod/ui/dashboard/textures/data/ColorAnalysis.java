package mchorse.bbs_mod.ui.dashboard.textures.data;

import it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap;
import mchorse.bbs_mod.data.IMapSerializable;
import mchorse.bbs_mod.data.types.BaseType;
import mchorse.bbs_mod.data.types.IntArrayType;
import mchorse.bbs_mod.data.types.ListType;
import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.colors.Color;
import mchorse.bbs_mod.utils.colors.Colors;
import mchorse.bbs_mod.utils.interps.Lerps;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.IntUnaryOperator;
import java.util.stream.Collectors;

public class ColorAnalysis implements IMapSerializable
{
    public static final int LIMIT = 300;

    public final List<Row> rows = new ArrayList<>();
    public final Set<Integer> selected = new LinkedHashSet<>();
    public final List<Swatch> colors = new ArrayList<>();
    public Integer anchor;
    public Order order = Order.PROXIMITY;
    public int width;
    public int height;
    public int totalColors;
    public short[] cells = new short[0];
    public boolean stale = true;

    public static double hueDelta(double a, double b)
    {
        return Math.abs(Lerps.normalizeYaw(a, b) - a);
    }

    public static double distanceSquared(Swatch a, Swatch b)
    {
        double x = a.x - b.x;
        double y = a.y - b.y;
        double z = a.v - b.v;

        return x * x + y * y + z * z;
    }

    public void analyze(int width, int height, IntUnaryOperator pixels)
    {
        this.width = width;
        this.height = height;

        Int2IntOpenHashMap counts = new Int2IntOpenHashMap();
        int length = this.width * this.height;

        for (int i = 0; i < length; i++)
        {
            int argb = pixels.applyAsInt(i);

            if (this.accepts(argb))
            {
                counts.addTo(argb & Colors.RGB, 1);
            }
        }

        this.totalColors = counts.size();

        Comparator<Frequency> priority = Comparator.comparingInt((Frequency color) -> color.count)
            .thenComparingInt((Frequency color) -> -color.first);
        PriorityQueue<Frequency> retained = new PriorityQueue<>(priority);

        for (int i = 0; i < length; i++)
        {
            int argb = pixels.applyAsInt(i);
            int rgb = argb & Colors.RGB;
            int count = counts.get(rgb);

            if (!this.accepts(argb) || count <= 0)
            {
                continue;
            }

            counts.put(rgb, -count);

            if (retained.size() < LIMIT)
            {
                retained.add(new Frequency(rgb, count, i));
            }
            else if (count > retained.peek().count)
            {
                retained.remove();
                retained.add(new Frequency(rgb, count, i));
            }
        }

        List<Frequency> frequencies = new ArrayList<>(retained);

        frequencies.sort(Comparator.comparingInt((color) -> color.first));
        this.colors.clear();

        Int2IntOpenHashMap indices = new Int2IntOpenHashMap();

        indices.defaultReturnValue(-1);

        for (Frequency frequency : frequencies)
        {
            indices.put(frequency.rgb, this.colors.size());
            this.colors.add(new Swatch(frequency.rgb, frequency.count));
        }

        this.cells = new short[length];
        Arrays.fill(this.cells, (short) -1);

        for (int i = 0; i < length; i++)
        {
            int argb = pixels.applyAsInt(i);

            if (this.accepts(argb))
            {
                this.cells[i] = (short) indices.get(argb & Colors.RGB);
            }
        }

        this.restoreRows();
        this.selected.clear();

        this.anchor = null;
        this.stale = false;
    }

    private boolean accepts(int argb)
    {
        return Colors.getA(argb) >= 250 / 255F;
    }

    private void restoreRows()
    {
        Map<Integer, Swatch> available = new HashMap<>();

        for (Swatch color : this.colors)
        {
            available.put(color.rgb, color);
        }

        for (Row row : this.rows)
        {
            List<Swatch> previous = new ArrayList<>(row.colors);

            row.colors.clear();

            for (Swatch color : previous)
            {
                Swatch replacement = available.remove(color.rgb);

                if (replacement != null)
                {
                    row.colors.add(replacement);
                }
            }
        }

        Row remaining = new Row();

        for (Swatch color : this.colors)
        {
            if (available.containsKey(color.rgb))
            {
                remaining.colors.add(color);
            }
        }

        this.order.sort(remaining.colors);

        if (!remaining.colors.isEmpty() || this.rows.isEmpty())
        {
            this.rows.add(remaining);
        }
    }

    public void sortRows()
    {
        for (Row row : this.rows)
        {
            this.order.sort(row.colors);
        }
    }

    public Row findRow(int rgb)
    {
        for (Row row : this.rows)
        {
            for (Swatch color : row.colors)
            {
                if (color.rgb == rgb)
                {
                    return row;
                }
            }
        }

        return null;
    }

    public void select(int rgb, boolean control, boolean shift)
    {
        Row row = this.findRow(rgb);

        if (shift && this.anchor != null && row != null && row == this.findRow(this.anchor))
        {
            int from = 0;
            int to = 0;

            for (int i = 0; i < row.colors.size(); i++)
            {
                int value = row.colors.get(i).rgb;

                if (value == this.anchor)
                {
                    from = i;
                }

                if (value == rgb)
                {
                    to = i;
                }
            }

            this.selected.clear();

            for (int i = Math.min(from, to); i <= Math.max(from, to); i++)
            {
                this.selected.add(row.colors.get(i).rgb);
            }
        }
        else
        {
            if (!control || shift)
            {
                this.selected.clear();
            }

            if (!this.selected.add(rgb))
            {
                this.selected.remove(rgb);
            }

            this.anchor = rgb;
        }
    }

    public void selectRow(Row row)
    {
        this.selected.clear();
        this.anchor = null;

        for (Swatch color : row.colors)
        {
            this.selected.add(color.rgb);
            this.anchor = color.rgb;
        }
    }

    private List<Swatch> pullSelection()
    {
        List<Swatch> moving = new ArrayList<>();

        for (Row row : this.rows)
        {
            row.colors.removeIf((Swatch color) ->
            {
                if (this.selected.contains(color.rgb))
                {
                    moving.add(color);

                    return true;
                }

                return false;
            });
        }

        return moving;
    }

    public void moveSelection(Row target, int index)
    {
        if (this.rows.contains(target))
        {
            List<Swatch> moving = this.pullSelection();

            target.colors.addAll(MathUtils.clamp(index, 0, target.colors.size()), moving);
        }
    }

    public void addRow()
    {
        Row row = new Row();

        row.colors.addAll(this.pullSelection());
        this.rows.add(row);
    }

    public void deleteRow(Row row)
    {
        int index = this.rows.indexOf(row);

        if (index >= 0 && this.rows.size() > 1)
        {
            this.rows.remove(index);
            this.rows.get(Math.max(0, index - 1)).colors.addAll(row.colors);
        }
    }

    public String copyHex()
    {
        return this.rows.stream()
            .filter((Row row) -> !row.colors.isEmpty())
            .map((Row row) ->
                row.colors.stream()
                    .map(Swatch::hex)
                    .collect(Collectors.joining(" "))
            )
            .collect(Collectors.joining("\n"));
    }

    public void invalidate()
    {
        this.stale = true;
        this.cells = new short[0];
    }

    @Override
    public void toData(MapType data)
    {
        ListType rows = new ListType();

        for (Row row : this.rows)
        {
            rows.add(new IntArrayType(row.colors.stream().mapToInt((Swatch color) -> color.rgb).toArray()));
        }

        data.put("rows", rows);
        data.putString("order", this.order.name());
    }

    @Override
    public void fromData(MapType data)
    {
        this.order = Order.PROXIMITY;

        for (Order order : Order.values())
        {
            if (order.name().equals(data.getString("order")))
            {
                this.order = order;

                break;
            }
        }

        Map<Integer, Swatch> available = new HashMap<>();

        for (Swatch color : this.colors)
        {
            available.put(color.rgb, color);
        }

        this.rows.clear();

        Set<Integer> seen = new LinkedHashSet<>();
        List<Swatch> restored = new ArrayList<>();

        for (BaseType entry : data.getList("rows"))
        {
            if (!(entry instanceof IntArrayType values))
            {
                continue;
            }

            Row row = new Row();

            for (int value : values.value)
            {
                int rgb = value & Colors.RGB;

                if (seen.size() >= LIMIT || !seen.add(rgb))
                {
                    continue;
                }

                Swatch color = available.get(rgb);

                if (color == null)
                {
                    color = new Swatch(rgb, 0);
                }

                row.colors.add(color);
                restored.add(color);
            }

            this.rows.add(row);
        }

        if (!available.keySet().equals(seen))
        {
            this.colors.clear();
            this.colors.addAll(restored);
            this.invalidate();
        }

        this.selected.retainAll(seen);
        this.anchor = null;
    }

    public enum Order
    {
        PROXIMITY(Order::sortProximity),
        HUE((List<Swatch> colors) -> colors.sort((Swatch a, Swatch b) ->
        {
            boolean neutralA = a.s < 0.1;
            boolean neutralB = b.s < 0.1;

            if (neutralA != neutralB)
            {
                return neutralA ? -1 : 1;
            }

            int hue = neutralA ? 0 : Double.compare(a.h, b.h);

            return hue == 0 ? Double.compare(a.v, b.v) : hue;
        })),
        LIGHTNESS((List<Swatch> colors) -> colors.sort(Comparator.comparingDouble((Swatch color) -> color.v).thenComparingDouble((Swatch color) -> color.h))),
        SATURATION((List<Swatch> colors) -> colors.sort(Comparator.comparingDouble((Swatch color) -> color.s).thenComparingDouble((Swatch color) -> color.v)));

        private final Consumer<List<Swatch>> sorter;

        private static void sortProximity(List<Swatch> colors)
        {
            List<Swatch> remaining = new ArrayList<>(colors);
            Swatch current = remaining.get(0);

            for (Swatch color : remaining)
            {
                if (color.v < current.v)
                {
                    current = color;
                }
            }

            colors.clear();
            remaining.remove(current);
            colors.add(current);

            while (!remaining.isEmpty())
            {
                Swatch next = remaining.get(0);
                double best = distanceSquared(current, next);

                for (Swatch color : remaining)
                {
                    double distance = distanceSquared(current, color);

                    if (distance < best)
                    {
                        best = distance;
                        next = color;
                    }
                }

                remaining.remove(next);
                colors.add(next);
                current = next;
            }
        }

        Order(Consumer<List<Swatch>> sorter)
        {
            this.sorter = sorter;
        }

        public void sort(List<Swatch> colors)
        {
            if (!colors.isEmpty())
            {
                this.sorter.accept(colors);
            }
        }
    }

    private static class Frequency
    {
        private final int rgb;
        private final int count;
        private final int first;

        private Frequency(int rgb, int count, int first)
        {
            this.rgb = rgb;
            this.count = count;
            this.first = first;
        }
    }

    public static class Swatch
    {
        public final int rgb;
        public final int count;
        public final double h;
        public final double s;
        public final double v;
        public final double x;
        public final double y;

        public Swatch(int rgb, int count)
        {
            this.rgb = rgb;
            this.count = count;

            Color hsv = Colors.RGBtoHSV(Colors.getR(rgb), Colors.getG(rgb), Colors.getB(rgb));

            this.h = hsv.r * 360D;
            this.s = hsv.g;
            this.v = hsv.b;
            this.x = this.s * Math.cos(Math.toRadians(this.h));
            this.y = this.s * Math.sin(Math.toRadians(this.h));
        }

        public String hex()
        {
            return Color.rgb(this.rgb).stringify().toUpperCase(Locale.ROOT);
        }
    }

    public static class Row
    {
        public final List<Swatch> colors = new ArrayList<>();
    }

    public static class Statistics
    {
        public final int count;
        public double shiftH = Double.NaN;
        public double shiftS = Double.NaN;
        public double shiftV = Double.NaN;
        public double minH;
        public double maxH;
        public double minS = 1;
        public double maxS;
        public double minV = 1;
        public double maxV;
        public double hueSpan;
        public double linearity = Double.NaN;

        public Statistics(List<Swatch> colors)
        {
            this.count = colors.size();

            if (colors.isEmpty())
            {
                return;
            }

            double sx = 0;
            double sy = 0;

            for (Swatch color : colors)
            {
                sx += Math.cos(Math.toRadians(color.h));
                sy += Math.sin(Math.toRadians(color.h));
                this.minS = Math.min(this.minS, color.s);
                this.maxS = Math.max(this.maxS, color.s);
                this.minV = Math.min(this.minV, color.v);
                this.maxV = Math.max(this.maxV, color.v);
            }

            double mean = (Math.toDegrees(Math.atan2(sy, sx)) + 360) % 360;
            double min = Double.POSITIVE_INFINITY;
            double max = Double.NEGATIVE_INFINITY;

            for (Swatch color : colors)
            {
                double delta = Lerps.normalizeYaw(mean, color.h) - mean;

                min = Math.min(min, delta);
                max = Math.max(max, delta);
            }

            this.minH = (mean + min + 360) % 360;
            this.maxH = (mean + max + 360) % 360;
            this.hueSpan = max - min;

            if (colors.size() < 2)
            {
                return;
            }

            double sh = 0;
            double ss = 0;
            double sv = 0;
            double ux = 0;
            double uy = 0;
            double uz = 0;
            int steps = colors.size() - 1;

            for (int i = 0; i < steps; i++)
            {
                Swatch a = colors.get(i);
                Swatch b = colors.get(i + 1);

                sh += hueDelta(a.h, b.h);
                ss += Math.abs(a.s - b.s);
                sv += Math.abs(a.v - b.v);

                double dx = b.x - a.x;
                double dy = b.y - a.y;
                double dz = b.v - a.v;
                double length = Math.sqrt(dx * dx + dy * dy + dz * dz);

                if (length > 1e-9)
                {
                    ux += dx / length;
                    uy += dy / length;
                    uz += dz / length;
                }
            }

            this.shiftH = sh / steps;
            this.shiftS = ss / steps;
            this.shiftV = sv / steps;
            this.linearity = colors.size() < 3 ? Double.NaN : Math.sqrt(ux * ux + uy * uy + uz * uz) / steps;
        }
    }
}
