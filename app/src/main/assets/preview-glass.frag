#ifdef GL_FRAGMENT_PRECISION_HIGH
precision highp float;
#else
precision mediump float;
#endif
uniform sampler2D scene;
uniform vec2 size;
uniform float density;
varying vec2 uv;

void main() {
    vec2 halfSize = size * .5;
    float radius = min(halfSize.x, halfSize.y);
    vec2 p = (uv - .5) * size;
    vec2 nearest = clamp(p, -halfSize + radius, halfSize - radius);
    vec2 normal = p - nearest;
    float len = length(normal);
    float depth = radius - len;
    if (depth < -.5) discard;
    normal /= max(len, .001);
    float edge = 1.0 - smoothstep(0.0, 7.0*density, depth);
    vec2 sampleUV = uv - normal * edge * edge * (4.8*density) / size;
    vec2 blur = vec2((2.3 + edge)*density) / size;
    vec3 color = texture2D(scene, sampleUV).rgb * .36;
    color += .16 * (texture2D(scene, sampleUV+blur).rgb + texture2D(scene, sampleUV-blur).rgb
                  + texture2D(scene, sampleUV+vec2(blur.x,-blur.y)).rgb
                  + texture2D(scene, sampleUV+vec2(-blur.x,blur.y)).rgb);
    float luma = dot(color, vec3(.2126,.7152,.0722));
    vec3 glass = color * mix(.57,.31,smoothstep(.20,.85,luma)) + vec3(.07,.073,.085);
    float rim = 1.0 - smoothstep(.20*density, 1.25*density, depth);
    float specular = .08 + .30 * max(0.0, dot(normal,vec2(-.60,.80)));
    glass += rim * specular;
    vec3 original = texture2D(scene, uv).rgb;
    gl_FragColor = vec4(mix(original, glass, smoothstep(-.45,.65,depth)), 1.);
}
