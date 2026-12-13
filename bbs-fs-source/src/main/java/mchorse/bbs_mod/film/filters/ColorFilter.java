package mchorse.bbs_mod.film.filters;

import mchorse.bbs_mod.data.types.BaseType;
import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.data.types.StringType;
import mchorse.bbs_mod.settings.values.base.BaseValueGroup;
import mchorse.bbs_mod.settings.values.core.ValueColor;
import mchorse.bbs_mod.settings.values.core.ValueGroup;
import mchorse.bbs_mod.settings.values.core.ValueString;
import mchorse.bbs_mod.settings.values.numeric.ValueFloat;
import mchorse.bbs_mod.settings.values.numeric.ValueBoolean;
import mchorse.bbs_mod.utils.colors.Color;

public class ColorFilter extends ValueGroup
{
    public final ValueString type = new ValueString("type", "");
    public final ValueBoolean enabled = new ValueBoolean("enabled", true);
    public final ValueFloat strength = new ValueFloat("strength", 1F);
    public final ValueGroup settings = new ValueGroup("settings");

    private BaseType unknownSettings;

    public ColorFilter(String id, ColorFilterType type)
    {
        super(id);

        this.type.invisible();
        this.add(this.type);
        this.add(this.enabled);
        this.add(this.strength);
        this.add(this.settings);
        this.setup(type == null ? "" : type.id);
    }

    public ColorFilterType getType()
    {
        return ColorFilterType.fromId(this.type.get());
    }

    private void setup(String id)
    {
        this.type.fromData(new StringType(id));
        this.settings.removeAll();
        this.unknownSettings = null;

        ColorFilterType type = this.getType();

        if (type != null)
        {
            for (ColorFilterType.Parameter parameter : type.parameters)
            {
                if (parameter.isColor())
                {
                    this.settings.add(new ValueColor(parameter.id(), Color.rgb(parameter.color())));
                }
                else
                {
                    this.settings.add(new ValueFloat(parameter.id(), parameter.neutral()));
                }
            }
        }
    }

    /** The shader's parameter slots, filled in the order of the type's parameters. */
    public float[] getParameters()
    {
        float[] values = new float[ColorFilterType.SLOTS];
        ColorFilterType type = this.getType();
        int slot = 0;

        if (type == null)
        {
            return values;
        }

        for (ColorFilterType.Parameter parameter : type.parameters)
        {
            if (parameter.isColor())
            {
                Color color = ((ValueColor) this.settings.get(parameter.id())).get();
                Color fallback = Color.rgb(parameter.color());

                slot = this.putSlot(values, slot, Float.isFinite(color.r) ? color.r : fallback.r);
                slot = this.putSlot(values, slot, Float.isFinite(color.g) ? color.g : fallback.g);
                slot = this.putSlot(values, slot, Float.isFinite(color.b) ? color.b : fallback.b);
            }
            else
            {
                slot = this.putSlot(values, slot, this.getValue(parameter));
            }
        }

        return values;
    }

    private int putSlot(float[] values, int slot, float value)
    {
        if (slot < values.length)
        {
            values[slot] = value;
        }

        return slot + 1;
    }

    private float getValue(ColorFilterType.Parameter parameter)
    {
        float value = ((ValueFloat) this.settings.get(parameter.id())).get();

        return Float.isFinite(value) ? value : parameter.neutral();
    }

    public float getStrength()
    {
        float strength = this.strength.get();

        return Float.isFinite(strength) ? strength : 0F;
    }

    public boolean isActive()
    {
        ColorFilterType type = this.getType();

        if (!this.enabled.get() || this.getStrength() == 0F || type == null)
        {
            return false;
        }

        for (ColorFilterType.Parameter parameter : type.parameters)
        {
            if (parameter.isColor() || this.getValue(parameter) != parameter.neutral())
            {
                return true;
            }
        }

        return false;
    }

    @Override
    public void copy(BaseValueGroup group)
    {
        this.fromData(group.toData());
    }

    @Override
    public BaseType toData()
    {
        MapType data = (MapType) super.toData();

        if (this.unknownSettings != null)
        {
            data.put("settings", this.unknownSettings.copy());
        }

        return data;
    }

    @Override
    public void fromData(BaseType data)
    {
        if (!BaseType.isMap(data))
        {
            return;
        }

        String type = data.asMap().getString("type");

        if (!this.type.get().equals(type))
        {
            this.setup(type);
        }

        super.fromData(data);

        if (this.getType() == null && data.asMap().has("settings"))
        {
            this.unknownSettings = data.asMap().get("settings").copy();
        }
    }
}
