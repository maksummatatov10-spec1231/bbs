#version 330

layout(std140) uniform FilterInfo
{
    int FilterType;
    float Strength;
    float TanHalfFov;
    float FilterMode;
    vec4 Parameters0;
    vec4 Parameters1;
};

float parameter(int index)
{
    return index < 4 ? Parameters0[index] : Parameters1[index - 4];
}

uniform sampler2D Sampler0;
uniform sampler2D Sampler3;

layout(location = 0) in vec2 texCoord;
layout(location = 0) out vec4 fragColor;

const vec3 LUMA = vec3(0.2126, 0.7152, 0.0722);
const float HALF_PI = 1.5707963;
const vec4 BLACK = vec4(0.0, 0.0, 0.0, 1.0);

vec3 toLinear(vec3 color)
{
    vec3 magnitude = abs(color);
    vec3 linear = mix(pow((magnitude + 0.055) / 1.055, vec3(2.4)), magnitude / 12.92, lessThanEqual(magnitude, vec3(0.04045)));

    return sign(color) * linear;
}

vec3 toSRGB(vec3 color)
{
    vec3 magnitude = abs(color);
    vec3 srgb = mix(1.055 * pow(magnitude, vec3(1.0 / 2.4)) - 0.055, magnitude * 12.92, lessThanEqual(magnitude, vec3(0.0031308)));

    return sign(color) * srgb;
}

/* The W3C "color" blend mode: the hue and saturation of the tint with the
 * luminance of the source, so black stays black and white stays white. */
vec3 colorize(vec3 color, vec3 tint)
{
    float luma = clamp(dot(color, LUMA), 0.0, 1.0);
    vec3 result = tint + (luma - dot(tint, LUMA));
    float low = min(result.r, min(result.g, result.b));
    float high = max(result.r, max(result.g, result.b));

    if (low < 0.0)
    {
        result = luma + (result - luma) * luma / max(luma - low, 0.0001);
    }

    if (high > 1.0)
    {
        result = luma + (result - luma) * (1.0 - luma) / max(high - luma, 0.0001);
    }

    return result;
}

/* 0 degrees runs from left to right, counter-clockwise. The ramp ends at the frame corners at any angle */
vec3 colorRamp(vec2 uv)
{
    vec2 size = vec2(textureSize(Sampler0, 0));
    vec2 aspect = vec2(size.x / size.y, 1.0);
    float angle = radians(parameter(6));
    vec2 direction = vec2(cos(angle), sin(angle));
    float factor = clamp(dot((uv * 2.0 - 1.0) * aspect, direction) / dot(aspect, abs(direction)), -1.0, 1.0) * 0.5 + 0.5;
    vec3 first = vec3(parameter(0), parameter(1), parameter(2));
    vec3 second = vec3(parameter(3), parameter(4), parameter(5));

    return toSRGB(mix(toLinear(first), toLinear(second), factor));
}

/* Size 1 is the ellipse that touches the frame edges. The falloff runs outward from it */
vec3 vignette(vec3 color, vec2 uv)
{
    float radius = length(uv * 2.0 - 1.0);
    float factor = smoothstep(0.0, 1.0, (radius - parameter(0)) / max(parameter(1), 0.0001));
    vec3 tint = vec3(parameter(2), parameter(3), parameter(4));

    return toSRGB(mix(toLinear(color), toLinear(tint), factor));
}

vec3 shiftHue(vec3 color, float degrees)
{
    float high = max(color.r, max(color.g, color.b));
    float low = min(color.r, min(color.g, color.b));
    float chroma = high - low;

    if (chroma < 0.000001)
    {
        return color;
    }

    float hue;

    if (high == color.r)
    {
        hue = (color.g - color.b) / chroma;
    }
    else if (high == color.g)
    {
        hue = 2.0 + (color.b - color.r) / chroma;
    }
    else
    {
        hue = 4.0 + (color.r - color.g) / chroma;
    }

    hue = fract(hue / 6.0 + degrees / 360.0);
    vec3 ramp = clamp(abs(fract(hue + vec3(0.0, 2.0 / 3.0, 1.0 / 3.0)) * 6.0 - 3.0) - 1.0, 0.0, 1.0);

    return low + chroma * ramp;
}

/* k = 1 is rectilinear, 0.5 stereographic, 0 equidistant, -0.5 equisolid, -1 orthographic */
float projectLens(float theta, float k)
{
    if (abs(k) < 0.0001)
    {
        return theta;
    }

    return k > 0.0 ? tan(k * theta) / k : sin(k * theta) / k;
}

float unprojectLens(float radius, float k)
{
    if (abs(k) < 0.0001)
    {
        return radius;
    }

    return k > 0.0 ? atan(k * radius) / k : asin(clamp(k * radius, -1.0, 1.0)) / k;
}

vec4 fishEye(vec2 uv)
{
    vec2 size = vec2(textureSize(Sampler0, 0));
    vec2 aspect = vec2(size.x / size.y, 1.0);
    float k = 1.0 - clamp(parameter(0) * Strength, 0.0, 2.0);
    float zoom = max(mix(1.0, parameter(1), Strength), 0.0001);
    float diagonal = length(aspect);
    float focal = diagonal / projectLens(atan(diagonal * TanHalfFov), k) * zoom;
    vec2 point = (uv * 2.0 - 1.0) * aspect;
    float radius = length(point);
    float theta = unprojectLens(radius / focal, k);

    if (theta >= HALF_PI)
    {
        return BLACK;
    }

    vec2 source = point * (tan(theta) / max(radius, 0.000001) / TanHalfFov) / aspect * 0.5 + 0.5;

    if (any(lessThan(source, vec2(0.0))) || any(greaterThan(source, vec2(1.0))))
    {
        return BLACK;
    }

    vec4 color = texture(Sampler0, source);
    float softness = clamp(parameter(2) * Strength, 0.0, 1.0);

    if (softness > 0.0 && radius > 0.000001)
    {
        vec2 direction = abs(point / radius);
        float extent = min(aspect.x / max(direction.x, 0.000001), 1.0 / max(direction.y, 0.000001));
        float edge = focal * projectLens(atan(extent * TanHalfFov), k);

        color = mix(BLACK, color, smoothstep(0.0, softness * edge, edge - radius));
    }

    return color;
}

/* Samples from red (pushed outward) to blue (pulled inward), weighted by a red-green-blue ramp */
vec4 chromaticAberration(vec2 uv)
{
    vec2 size = vec2(textureSize(Sampler0, 0));
    vec2 aspect = vec2(size.x / size.y, 1.0);
    vec2 offset = uv - 0.5;
    float radius = length(offset * aspect) / length(aspect * 0.5);
    vec2 shift = offset * (parameter(0) * Strength * 0.01) * pow(max(radius, 0.0001), max(parameter(1), 0.0) - 1.0);
    vec3 color = vec3(0.0);
    vec3 total = vec3(0.0);

    for (int i = 0; i < 9; i++)
    {
        float t = float(i) / 8.0;
        vec3 weight = vec3(max(1.0 - 2.0 * t, 0.0), 1.0 - abs(2.0 * t - 1.0), max(2.0 * t - 1.0, 0.0));

        color += texture(Sampler0, uv + shift * (1.0 - 2.0 * t)).rgb * weight;
        total += weight;
    }

    return vec4(color / total, texture(Sampler0, uv).a);
}

vec4 pixelize(vec2 uv)
{
    ivec2 size = textureSize(Sampler0, 0);
    vec2 center = vec2(size / 2);
    float scale = max(mix(1.0, parameter(0), Strength), 1.0);
    vec2 block = floor((uv * vec2(size) - center) / scale);
    ivec2 texel = ivec2(floor((block + 0.5) * scale + center));

    return texelFetch(Sampler0, clamp(texel, ivec2(0), size - 1), 0);
}

vec3 brightBloom(vec3 srgb)
{
    vec3 color = max(toLinear(srgb), vec3(0.0));
    float threshold = toLinear(vec3(max(parameter(1), 0.0))).x;
    float knee = threshold * 0.5 + 0.00001;
    float brightness = max(color.r, max(color.g, color.b));
    float soft = clamp(brightness - threshold + knee, 0.0, 2.0 * knee);

    soft = soft * soft / (4.0 * knee);

    return color * max(soft, brightness - threshold) / max(brightness, 0.00001);
}

vec3 bloomTap(vec2 uv, bool prefilter)
{
    vec3 color = texture(Sampler0, uv).rgb;

    return prefilter ? brightBloom(color) : color;
}

vec3 bloomKaris(vec3 a, vec3 b, vec3 c, vec3 d, float weight, inout float total)
{
    vec3 average = (a + b + c + d) * 0.25;
    float scaled = weight / (1.0 + dot(average, LUMA));

    total += scaled;

    return average * scaled;
}

/* 13-tap downsample with a Karis-weighted prefilter on the first level. */
vec3 bloomDownsample(vec2 uv, bool prefilter)
{
    vec2 texel = 1.0 / vec2(textureSize(Sampler0, 0));

    vec3 a = bloomTap(uv + texel * vec2(-2.0, 2.0), prefilter);
    vec3 b = bloomTap(uv + texel * vec2(0.0, 2.0), prefilter);
    vec3 c = bloomTap(uv + texel * vec2(2.0, 2.0), prefilter);
    vec3 d = bloomTap(uv + texel * vec2(-2.0, 0.0), prefilter);
    vec3 e = bloomTap(uv, prefilter);
    vec3 f = bloomTap(uv + texel * vec2(2.0, 0.0), prefilter);
    vec3 g = bloomTap(uv + texel * vec2(-2.0, -2.0), prefilter);
    vec3 h = bloomTap(uv + texel * vec2(0.0, -2.0), prefilter);
    vec3 i = bloomTap(uv + texel * vec2(2.0, -2.0), prefilter);
    vec3 j = bloomTap(uv + texel * vec2(-1.0, 1.0), prefilter);
    vec3 k = bloomTap(uv + texel * vec2(1.0, 1.0), prefilter);
    vec3 l = bloomTap(uv + texel * vec2(-1.0, -1.0), prefilter);
    vec3 m = bloomTap(uv + texel * vec2(1.0, -1.0), prefilter);

    if (prefilter)
    {
        float total = 0.0;
        vec3 color = bloomKaris(j, k, l, m, 0.5, total);

        color += bloomKaris(a, b, d, e, 0.125, total);
        color += bloomKaris(b, c, e, f, 0.125, total);
        color += bloomKaris(d, e, g, h, 0.125, total);
        color += bloomKaris(e, f, h, i, 0.125, total);

        return color / total;
    }

    return e * 0.125 + (a + c + g + i) * 0.03125 + (b + d + f + h) * 0.0625 + (j + k + l + m) * 0.125;
}

vec3 bloomTent(sampler2D mip, vec2 uv)
{
    vec2 texel = 1.0 / vec2(textureSize(mip, 0));
    vec3 color = texture(mip, uv).rgb * 4.0;

    color += (texture(mip, uv + vec2(-texel.x, 0.0)).rgb + texture(mip, uv + vec2(texel.x, 0.0)).rgb) * 2.0;
    color += (texture(mip, uv + vec2(0.0, -texel.y)).rgb + texture(mip, uv + vec2(0.0, texel.y)).rgb) * 2.0;
    color += texture(mip, uv - texel).rgb + texture(mip, uv + texel).rgb;
    color += texture(mip, uv + vec2(-texel.x, texel.y)).rgb + texture(mip, uv + vec2(texel.x, -texel.y)).rgb;

    return color / 16.0;
}

vec4 bloom(vec2 uv)
{
    int mode = int(FilterMode + 0.5);

    if (mode == 0 || mode == 1)
    {
        return vec4(bloomDownsample(uv, mode == 0), 1.0);
    }

    if (mode == 2)
    {
        return vec4(mix(texture(Sampler3, uv).rgb, bloomTent(Sampler0, uv), clamp(parameter(2), 0.0, 1.0)), 1.0);
    }

    vec4 source = texture(Sampler0, uv);
    vec3 result = toSRGB(toLinear(source.rgb) + bloomTent(Sampler3, uv) * max(parameter(0), 0.0) * Strength);

    return vec4(result, source.a);
}

void main()
{
    if (FilterType == 9)
    {
        fragColor = bloom(texCoord);
        return;
    }

    if (FilterType == 6)
    {
        fragColor = fishEye(texCoord);

        return;
    }
    else if (FilterType == 7)
    {
        fragColor = chromaticAberration(texCoord);

        return;
    }
    else if (FilterType == 11)
    {
        fragColor = pixelize(texCoord);

        return;
    }

    vec4 source = texture(Sampler0, texCoord);
    vec3 color = source.rgb;

    if (FilterType == 0)
    {
        color = toSRGB(toLinear(color) * exp2(parameter(0)));
    }
    else if (FilterType == 1)
    {
        color = (color - 0.5) * parameter(1) + 0.5 + parameter(0);
    }
    else if (FilterType == 2)
    {
        if (parameter(0) != 0.0)
        {
            color = shiftHue(color, parameter(0));
        }

        color = mix(vec3(dot(color, LUMA)), color, parameter(1));
    }
    else if (FilterType == 3)
    {
        vec3 bias = vec3(parameter(0) * 0.5 + parameter(1) * 0.25, -parameter(1) * 0.25, -parameter(0) * 0.5 + parameter(1) * 0.25);
        vec3 balance = exp2(bias - max(bias.r, max(bias.g, bias.b)));

        color *= balance / dot(balance, LUMA);
    }
    else if (FilterType == 4)
    {
        float range = parameter(1) - parameter(0);

        if (abs(range) < 0.0001)
        {
            range = range < 0.0 ? -0.0001 : 0.0001;
        }

        vec3 levels = clamp((color - parameter(0)) / range, 0.0, 1.0);

        if (parameter(2) == 0.0)
        {
            color = step(vec3(1.0), levels);
        }
        else
        {
            color = pow(levels, vec3(1.0 / parameter(2)));

            if (parameter(2) < 0.0)
            {
                color = mix(color, vec3(65504.0), equal(levels, vec3(0.0)));
            }
        }
    }
    else if (FilterType == 5)
    {
        float high = max(color.r, max(color.g, color.b));
        float low = min(color.r, min(color.g, color.b));
        float saturation = clamp((high - low) / max(abs(high), 0.0001), 0.0, 1.0);

        color = mix(vec3(dot(color, LUMA)), color, 1.0 + parameter(0) * (1.0 - saturation));
    }
    else if (FilterType == 8)
    {
        color = colorize(color, colorRamp(texCoord));
    }
    else if (FilterType == 10)
    {
        color = vignette(color, texCoord);
    }

    vec3 result = mix(source.rgb, color, Strength);

    fragColor = vec4(clamp(mix(result, source.rgb, isnan(result)), -65504.0, 65504.0), source.a);
}
