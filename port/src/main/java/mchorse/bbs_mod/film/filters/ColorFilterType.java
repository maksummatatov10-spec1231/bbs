package mchorse.bbs_mod.film.filters;

import java.util.List;

public enum ColorFilterType
{
    EXPOSURE("exposure", 0, new Parameter("exposure", 0F)),
    BRIGHTNESS_CONTRAST("brightness_contrast", 1, new Parameter("brightness", 0F), new Parameter("contrast", 1F)),
    HUE_SATURATION("hue_saturation", 2, new Parameter("hue", 0F), new Parameter("saturation", 1F)),
    TEMPERATURE_TINT("temperature_tint", 3, new Parameter("temperature", 0F), new Parameter("tint", 0F)),
    LEVELS("levels", 4, new Parameter("black_point", 0F), new Parameter("white_point", 1F), new Parameter("gamma", 1F)),
    VIBRANCE("vibrance", 5, new Parameter("vibrance", 0F)),
    FISH_EYE("fish_eye", 6, new Parameter("distortion", 0F), new Parameter("zoom", 1F), new Parameter("softness", 0F)),
    CHROMATIC_ABERRATION("chromatic_aberration", 7, new Parameter("amount", 0F), new Parameter("falloff", 1F)),
    COLORIZE("colorize", 8, Parameter.color("color", 0xe0a060), Parameter.color("second_color", 0xe0a060), new Parameter("rotation", 0F)),
    BLOOM("bloom", 9, new Parameter("intensity", 0F), new Parameter("threshold", 0.8F), new Parameter("radius", 0.7F)),
    VIGNETTE("vignette", 10, new Parameter("size", 0.75F), new Parameter("falloff", 1F), Parameter.color("color", 0x000000)),
    PIXELIZE("pixelize", 11, new Parameter("resolution", 1F));

    /** Must match the size of the {@code Parameters} uniform in film_color.json and film_color.fsh */
    public static final int SLOTS = 8;

    private static final List<ColorFilterType> TYPES = List.of(values());

    public final String id;
    public final int shaderId;
    public final List<Parameter> parameters;

    public static ColorFilterType fromId(String id)
    {
        for (ColorFilterType type : TYPES)
        {
            if (type.id.equals(id))
            {
                return type;
            }
        }

        return null;
    }

    ColorFilterType(String id, int shaderId, Parameter... parameters)
    {
        this.id = id;
        this.shaderId = shaderId;
        this.parameters = List.of(parameters);
    }

    /**
     * A float parameter takes one shader slot. A color parameter ({@code color} is not null)
     * takes three (RGB) and has no neutral value, so a filter with it always changes the image.
     */
    public record Parameter(String id, float neutral, Integer color)
    {
        public Parameter(String id, float neutral)
        {
            this(id, neutral, null);
        }

        public static Parameter color(String id, int rgb)
        {
            return new Parameter(id, 0F, rgb);
        }

        public boolean isColor()
        {
            return this.color != null;
        }
    }
}
