#ifdef GL_FRAGMENT_PRECISION_HIGH
precision highp float;
#else
precision mediump float;
#endif
varying vec2 vTexCoord;
uniform sampler2D uImage;
uniform vec2 uSize;
uniform vec2 uPrintSize; // Image Lab canonical 1800 px grid
uniform vec4 uColor;  // saturation, vibrance, exposure, contrast
uniform vec4 uTone;   // highlights, whites, blacks, noise
uniform vec2 uHue;
uniform vec3 uStyle;  // neon dither, independently adjustable glow, RGB shift
uniform vec4 uFxA;    // Fade, skin tone, dust, vignette
uniform vec4 uFxB;    // aberration, mist, sharpen, edge detail
uniform vec4 uDitherA; // depth, pattern offset X and Y, pattern scale
uniform vec2 uDitherB; // dot density, wave distortion
uniform vec4 uRingsA; // blend, spacing, line thickness, center X
uniform vec2 uRingsB; // center Y, scratches
uniform vec4 uCrtA; // blend, scanline pitch, softness, barrel distortion
uniform vec2 uCrtB; // edge vignette, phosphor cool/warm tint
uniform vec4 uGlitchA; // blend, row size, shift, corruption frequency
uniform vec2 uGlitchB; // grain, grayscale
uniform sampler2D uGlyphs; // two rows of real monospaced character shapes
uniform vec4 uAsciiA; // columns, contrast, brightness, black threshold
uniform vec2 uAsciiB; // character spacing, glyph size
uniform bool uAsciiEnabled;
uniform bool uAsciiColored;
uniform bool uAsciiDither;
uniform bool uAsciiSymbols;
uniform float uPatternScale; // source-pixels per display pixel, 1.0 for export
uniform bool uInvert;
uniform bool uOriginal;
uniform bool uExport;
uniform vec4 uGrain; // strength, size in reference pixels, roughness, colored
uniform vec2 uGlow; // threshold and isotropic radius
uniform vec2 uDetail;
uniform vec2 uHDR; // range in tone FBO, local contrast in final pass
uniform vec4 uFilm; // multiscale grain, stock response, halation, light leak
uniform int uDitherMethod; // 0 legacy Neon, 1 legacy Bayer, 2 Threshold, 3 Spoti, 4 LED, 5 Halftone
uniform int uDitherPalette; // 0 blue/orange/red, 1 mono, 2 quantized RGB


float hash(vec2 p) {
    // Stable per-cell noise. Unlike the old grain, coordinates never wrap modulo 256.
    p = fract(p * vec2(0.1031, 0.1030));
    p += dot(p, p.yx + 33.33);
    return fract((p.x + p.y) * p.x);
}

vec3 straight(vec4 c) {
    return c.a > 0.0001 ? c.rgb / c.a : vec3(0.0);
}

float luminance(vec3 c) {
    return dot(c, vec3(0.2126, 0.7152, 0.0722));
}

// Emission is selected per source sample. Coverage suppresses fringes at transparent edges.
vec3 bloomSource(vec2 uv, float threshold) {
    vec4 texel=texture2D(uImage,clamp(uv,0.0,1.0));
    vec3 rgb=straight(texel);
    float peak=max(rgb.r,max(rgb.g,rgb.b));
    float signal=max(luminance(rgb),peak*.66);
    float knee=smoothstep(threshold*.46, threshold+.16,signal);
    return texel.rgb * smoothstep(.005,.16,peak) * (.14+.86*knee);
}

float highlightSource(vec2 uv) {
    vec4 texel=texture2D(uImage,clamp(uv,0.0,1.0));
    return texel.a*smoothstep(.58,.94,luminance(straight(texel)));
}

// Ordered-dither threshold (4 x 4 Bayer). The visible texture itself remains
// irregular because dots are independently hashed in image-space cells.
float bayer4(vec2 p) {
    vec2 q = mod(floor(p), 4.0);
    float bx = mod(q.x, 2.0), by = mod(q.y, 2.0);
    float hx = floor(q.x * 0.5), hy = floor(q.y * 0.5);
    // Top-left 2x2 matrix: 0,2 / 3,1; top-right bits interleave.
    float low = (bx == by ? 0.0 : (bx > by ? 2.0 : 3.0));
    if (bx > 0.5 && by > 0.5) low = 1.0;
    float high = (hx == hy ? 0.0 : (hx > hy ? 2.0 : 3.0));
    if (hx > 0.5 && hy > 0.5) high = 1.0;
    return (4.0 * low + high + 0.5) / 16.0;
}

// Shared color mapping for Dither and ASCII, without adding texture to glyphs.
float neonWarmth(vec3 color) {
    return clamp(0.44 + (color.r - color.b) * 1.32
        + (color.r - color.g) * 0.43, 0.0, 1.0);
}

// The reference is false-color neon, not a conventional 2-color Bayer dither.
// Cold highlights run violet -> blue -> almost white; warm areas run magenta
// -> saturated red/orange, as in the provided tiger image.
vec3 neonPalette(float light, float warmth, float edge) {
    float t = clamp(light, 0.0, 1.0);
    float w = clamp(warmth, 0.0, 1.0);
    vec3 cold = mix(vec3(0.09, 0.23, 1.0), vec3(0.82, 0.79, 1.0), smoothstep(0.15, 0.86, t));
    vec3 hot = mix(vec3(1.0, 0.012, 0.48), vec3(1.0, 0.45, 0.015), smoothstep(0.21, 0.88, t));
    vec3 p = mix(cold, hot, w);
    // Magenta rim light around silhouettes, not flat purple everywhere.
    p = mix(p, vec3(1.0, 0.09, 0.67), edge * (0.19 + 0.25 * (1.0 - w)));
    return mix(p, vec3(0.91, 0.88, 1.0), smoothstep(0.79, 1.0, t) * (1.0 - w) * 0.65);
}


// Spoti Image Lab port. All samples are in the same source-space grid for preview/export.
float bayer2rank(vec2 p){
    vec2 b=mod(floor(p),2.0);
    return b.y<.5 ? (b.x<.5?0.0:2.0) : (b.x<.5?3.0:1.0);
}
float spotiThreshold(vec2 p,float matrixChoice){
    if(matrixChoice<.5)return (bayer2rank(p)+.5)/4.0;
    if(matrixChoice<1.5)return bayer4(p);
    return (16.0*bayer2rank(p)+4.0*bayer2rank(floor(p/2.0))+bayer2rank(floor(p/4.0))+.5)/64.0;
}
vec3 printSample(vec2 uv,vec3 paper){
    vec4 s=texture2D(uImage,clamp(uv,0.0,1.0));
    return s.rgb+paper*(1.0-s.a);
}
vec3 printCell(vec2 center,vec2 stepSize,vec3 paper){
    vec2 d=stepSize*.25;
    return .25*(printSample(center+vec2(-d.x,-d.y),paper)+printSample(center+vec2(d.x,-d.y),paper)+printSample(center+vec2(-d.x,d.y),paper)+printSample(center+d,paper));
}
vec3 spotiPrint(){
    vec3 shadow=vec3(0.05098039,0.00784314,0.13333333),midInk=vec3(0.87450980,0.16862745,0.42745098),coolInk=vec3(0.18823529,0.77254902,0.84705882),highInk=vec3(0.81568627,0.97647059,0.99607843);
    if(uDitherPalette==1){shadow=vec3(.067);midInk=vec3(.467);coolInk=midInk;highInk=vec3(1.0);}
    if(uDitherPalette==2){shadow=vec3(0.12941176,0.04705882,0.23921569);midInk=vec3(0.48235294,0.19215686,0.73333333);coolInk=vec3(0.94117647,0.47058824,0.16470588);highInk=vec3(1.00000000,0.81960784,0.54117647);}
    if(uDitherPalette==3){shadow=vec3(0.03137255,0.16078431,0.18431373);midInk=vec3(0.07843137,0.48627451,0.51372549);coolInk=vec3(0.90980392,0.47058824,0.21568627);highInk=vec3(1.00000000,0.87843137,0.69019608);}
    float pixel=max(1.0,floor(uDitherA.x+.5));
    vec2 count=ceil(uPrintSize/pixel),cell=min(floor(vTexCoord*uPrintSize/pixel),count-1.0);
    vec3 src=printCell((cell+.5)/count,1.0/count,shadow);
    float threshold=clamp(.5+(spotiThreshold(cell,uDitherB.y)-.5)*uDitherA.y,0.0,1.0);
    float l=clamp((luminance(src)-.5)*1.45+.5-.025,0.0,1.0);
    float black=uDitherA.z,white=max(black+.11,uDitherB.x);
    float v=clamp((l-black)/(white-black),0.0,1.0);
    float mid=clamp((uDitherA.w-black)/(white-black),.08,.92);
    bool cool=max(src.g,src.b)-src.r>12.0/255.0&&(src.g+src.b)*.5-src.r>7.0/255.0;
    vec3 ink=cool?coolInk:midInk;
    if(v<=0.0)return shadow;
    if(v>=1.0)return highInk;
    if(v<mid)return v/mid>threshold?ink:shadow;
    return (v-mid)/(1.0-mid)>threshold?highInk:ink;
}
vec4 premulInk(vec3 rgb,float alpha){return vec4(rgb*alpha,alpha);}
vec4 ledEmitter(float dist,float t,vec3 emission,vec3 core){
    float off=clamp(uDitherA.w,0.0,.15),a=off+(1.0-off)*t;
    float edge=clamp(uDitherA.y,.15,.38)/.85;
    float halo=clamp(uDitherA.z*t*t*.22,0.0,.5);
    vec3 center=mix(emission,core,pow(t,1.5));
    float k=dist/.85, p1=edge*.65,p2=edge*.92,p3=edge*1.12,p4=max(p3+.015,.61);
    vec4 s0=premulInk(center,a),s1=premulInk(emission,a*.92),s2=premulInk(emission,max(a*.10,halo)),s3=premulInk(emission,halo*.25);
    if(k<=p1)return s0;
    if(k<=p2)return mix(s0,s1,(k-p1)/(p2-p1));
    if(k<=p3)return mix(s1,s2,(k-p2)/(p3-p2));
    if(k<=p4)return mix(s2,s3,(k-p3)/(p4-p3));
    return mix(s3,vec4(0.0),clamp((k-p4)/(1.0-p4),0.0,1.0));
}
vec4 ledAt(vec2 cell,vec2 count,vec2 pos,vec3 emission,vec3 core,vec3 paper,bool primary){
    if(any(lessThan(cell,vec2(0.0)))||any(greaterThanEqual(cell,count)))return vec4(0.0);
    vec2 center=cell+.5,delta=(pos-center)*(uPrintSize/count);
    float pitch=min(uPrintSize.x/count.x,uPrintSize.y/count.y),dist=length(delta)/pitch;
    if(dist>=.85)return vec4(0.0);
    vec3 src;
    if(primary)src=printCell(center/count,1.0/count,paper);
    else src=printSample(center/count,paper);
    float l=clamp((luminance(src)-.5)*1.28+.5-.025,0.0,1.0);
    float light=clamp((l-uDitherB.y)/(1.0-uDitherB.y)*uDitherB.x,0.0,1.0);
    float t=floor(pow(light,1.3)*32.0+.5)/32.0;
    return ledEmitter(dist,t,emission,core);
}
vec3 ledMatrixPrint(){
    vec3 emission=vec3(1.00000000,0.59607843,0.18431373),core=vec3(1.00000000,0.94117647,0.72156863),paper=vec3(0.01176471,0.00784314,0.00784314);
    if(uDitherPalette==1){emission=vec3(0.94509804,0.19607843,0.18823529);core=vec3(1.00000000,0.82352941,0.69019608);paper=vec3(0.02745098,0.00784314,0.00784314);}
    if(uDitherPalette==2){emission=vec3(0.30196078,0.89019608,0.47058824);core=vec3(0.86274510,1.00000000,0.87843137);paper=vec3(0.00784314,0.02745098,0.01568627);}
    if(uDitherPalette==3){emission=vec3(0.25490196,0.72549020,1.00000000);core=vec3(0.88235294,0.98039216,1.00000000);paper=vec3(0.00784314,0.01960784,0.03529412);}
    if(uDitherPalette==4){emission=vec3(0.66274510,0.41568627,1.00000000);core=vec3(0.94509804,0.86274510,1.00000000);paper=vec3(0.02352941,0.01176471,0.03529412);}
    if(uDitherPalette==5){emission=vec3(1.00000000,0.83529412,0.62745098);core=vec3(1.00000000,0.99215686,0.94117647);paper=vec3(0.01568627,0.01176471,0.00784314);}
    float cols=max(1.0,min(floor(uDitherA.x+.5),floor(280.0*uPrintSize.x/uPrintSize.y)));
    vec2 count=vec2(cols,max(1.0,min(280.0,floor(uPrintSize.y/uPrintSize.x*cols+.5))));
    vec2 pos=vTexCoord*count,cell=min(floor(pos),count-1.0),side=step(vec2(.5),fract(pos))*2.0-1.0;
    // At most four emitters overlap; evaluate neighboring halos only within their optical radius.
    vec4 a=ledAt(cell+side,count,pos,emission,core,paper,false);
    vec4 b=ledAt(cell+vec2(side.x,0.0),count,pos,emission,core,paper,false);
    vec4 d=ledAt(cell+vec2(0.0,side.y),count,pos,emission,core,paper,false);
    vec4 e=ledAt(cell,count,pos,emission,core,paper,true);
    vec3 color=paper*(1.0-a.a)+a.rgb;color=color*(1.0-b.a)+b.rgb;
    color=color*(1.0-d.a)+d.rgb;return color*(1.0-e.a)+e.rgb;
}
vec3 halftonePrint(){
    vec3 ink=vec3(0.09019608,0.07450980,0.10980392),paper=vec3(0.96470588,0.94509804,0.90980392);
    if(uDitherPalette==1){ink=vec3(0.0);paper=vec3(1.0);}
    if(uDitherPalette==2){ink=vec3(0.83529412,0.71372549,1.00000000);paper=vec3(0.08235294,0.07058824,0.10588235);}
    if(uDitherPalette==3){paper=vec3(1.0);}
    if(uDitherPalette==4){ink=vec3(0.22352941,0.09019608,0.39607843);paper=vec3(1.00000000,0.60784314,0.21176471);}
    vec2 count=ceil(uPrintSize/max(3.0,floor(uDitherA.x+.5))),size=uPrintSize/count;
    vec2 pos=vTexCoord*count,cell=min(floor(pos),count-1.0);
    vec3 src=printCell((cell+.5)/count,1.0/count,paper);
    float l=clamp((luminance(src)-.5)*1.15+.5,0.0,1.0);
    float t=luminance(paper)<luminance(ink)?l:1.0-l;
    if(uDitherPalette==3)ink=src;
    vec2 local=abs(pos-cell-.5)*size;
    float r=sqrt(t)*min(size.x,size.y)*.5*uDitherA.y;
    float shape=uDitherA.z,dist=shape<.5?length(local):shape<1.5?max(local.x,local.y):local.y;
    float mask=r<.12?0.0:step(dist,r);
    return mix(paper,ink,mask);
}

void main() {
    vec4 source = texture2D(uImage, vTexCoord);
    vec3 c = straight(source);

    if (!uOriginal) {
        if (uTone.w > 0.0) {
            vec2 px = floor(vTexCoord * uSize);
            float fine = hash(px);
            float coarse = hash(floor(px * 0.53) + vec2(127.1, 311.7));
            c += (fine * 0.77 + coarse * 0.23 - 0.5) * uTone.w * 0.37;
        }
        // Tom de pele: selective warm/orange hue and luminosity adjustment.
        // This is an RGB color-range selection, not a face detector.
        if (uFxA.y > 0.001) {
            float redBlue = c.r - c.b;
            float redGreen = c.r - c.g;
            float warmMask = smoothstep(0.025, 0.24, redBlue)
                           * (1.0 - smoothstep(0.30, 0.69, abs(redGreen)))
                           * smoothstep(0.09, 0.28, luminance(c));
            vec3 skin = clamp(vec3(c.r * 1.08 + 0.022,
                                   c.g * 1.018 + 0.008,
                                   c.b * 0.89), 0.0, 1.0);
            c = mix(c, clamp(skin*(1.0+0.20*max(uFxA.y-1.0,0.0)),0.0,1.0),
                min(uFxA.y,1.0) * warmMask);
        }

        // Fade: film-matte tonal compression with raised blacks and muted whites.
        if (uFxA.x > 0.001) {
            float fade = uFxA.x;
            c = clamp(c * (1.0 - fade * 0.51)
                        + vec3(0.155 * fade), 0.0, 1.0);
        }

        // Edge-aware HDR microcontrast on the already graded tone texture.
        // Static images remain sharp; no temporal/ghosting displacement.
        if(uHDR.y>.001){
            vec2 px=vec2(2.5)/uSize;
            vec3 neighborhood=
                straight(texture2D(uImage,clamp(vTexCoord+vec2(px.x,0.),0.0,1.0)))+
                straight(texture2D(uImage,clamp(vTexCoord-vec2(px.x,0.),0.0,1.0)))+
                straight(texture2D(uImage,clamp(vTexCoord+vec2(0.,px.y),0.0,1.0)))+
                straight(texture2D(uImage,clamp(vTexCoord-vec2(0.,px.y),0.0,1.0)));
            neighborhood*=.25;
            vec3 detail=c-neighborhood;
            float edge=clamp(length(detail)*3.0,0.0,1.0);
            c=clamp(c+detail*uHDR.y*(.72+.40*edge),0.0,1.0);
        }

        // Nitidez: 4-tap unsharp mask, entirely skipped when set to zero.
        if (uFxB.z > 0.001) {
            vec2 onePixel = 1.35 / uSize;
            vec3 localAverage =
                straight(texture2D(uImage, vTexCoord + vec2(onePixel.x, 0.0))) +
                straight(texture2D(uImage, vTexCoord - vec2(onePixel.x, 0.0))) +
                straight(texture2D(uImage, vTexCoord + vec2(0.0, onePixel.y))) +
                straight(texture2D(uImage, vTexCoord - vec2(0.0, onePixel.y)));
            localAverage *= 0.25;
            c = clamp(c + (straight(source) - localAverage) * 1.35 * uFxB.z, 0.0, 1.0);
        }

        // Atmospheric lift: tonal only. No multi-tap blur or displaced samples.
        if (uFxB.y > 0.001) {
            float mist = clamp(uFxB.y * 0.34, 0.0, 0.68);
            float shadows = 1.0 - smoothstep(0.13, 0.84, luminance(c));
            vec3 atmosphere = clamp(c * 0.93 +
                vec3(0.16, 0.175, 0.19) * (0.35 + 0.65 * shadows),0.0,1.0);
            c = mix(c, atmosphere, mist);
        }

        if (uStyle.z > 0.001) {
            vec2 uv = vec2(1.0 + 5.0 * uStyle.z, 0.4 + 1.6 * uStyle.z) / uSize;
            vec3 left = straight(texture2D(uImage, vTexCoord - uv));
            vec3 right = straight(texture2D(uImage, vTexCoord + uv));
            c.r = mix(c.r, left.r, uStyle.z * 0.85);
            c.b = mix(c.b, right.b, uStyle.z * 0.85);
        }

        // Aberrações: radial lens fringe, distinct from the uniform RGB shift.
        if (uFxB.x > 0.001) {
            vec2 distanceFromCenter = (vTexCoord - 0.5) * 2.0;
            float radial = dot(distanceFromCenter, distanceFromCenter);
            vec2 separation = distanceFromCenter * radial *
                        (5.5 * uFxB.x) / uSize;
            float redChannel = straight(texture2D(uImage,
                 clamp(vTexCoord + separation, vec2(0.0), vec2(1.0)))).r;
            float blueChannel = straight(texture2D(uImage,
                 clamp(vTexCoord - separation, vec2(0.0), vec2(1.0)))).b;
            c.r = mix(c.r, redChannel, uFxB.x);
            c.b = mix(c.b, blueChannel, uFxB.x);
        }

        if (uStyle.x > 0.001 && uDitherMethod == 0) {
            // Five traits from the reference:
            // 1) nearly-black unlit background; 2) fine flowing horizontal
            // contour traces; 3) continuous cool/warm false-color bands;
            // 4) independent luminous dust; 5) bloom along illuminated edges.
            float amount = uStyle.x;
            vec2 pixel = (vTexCoord * uSize
                + (uDitherA.yz - vec2(0.5)) * uSize * 0.42)
                / max(1.0, uPatternScale);
            // Dither scaling happens in image space: controls are independent
            // from the resolution of the preview surface or exported PNG.
            pixel /= exp2((uDitherA.w - 0.5) * 3.1);
            float light = clamp(luminance(c), 0.0, 1.0);

            // Four filtered neighbor reads, only in dither mode. On GLES2 this
            // is far cheaper than generating intermediate full-resolution maps.
            vec2 texel = vec2(1.7 * max(1.0, uPatternScale)) / uSize;
            vec3 xc = straight(texture2D(uImage, vTexCoord + vec2(texel.x, 0.0)));
            vec3 xa = straight(texture2D(uImage, vTexCoord - vec2(texel.x, 0.0)));
            vec3 yc = straight(texture2D(uImage, vTexCoord + vec2(0.0, texel.y)));
            vec3 ya = straight(texture2D(uImage, vTexCoord - vec2(0.0, texel.y)));
            float hx = abs(luminance(xc) - luminance(xa));
            float hy = abs(luminance(yc) - luminance(ya));
            float rim = clamp((hx + hy) * 1.35, 0.0, 1.0);
            float detail = clamp((hx + hy) * 0.6, 0.0, 0.42);
            // Reference has deep black negative space, not a purple haze.
            float signal = smoothstep(0.06, 0.91, light);
            float silhouette = smoothstep(0.075, 0.29, light + rim * 0.26);

            // Posterize and ordered-dither LOCAL luminance, preserving smooth
            // contours with sparse stipple in darker halftone cells.
            float ordered = bayer4(pixel * 0.63);
            float levels = clamp(light + (ordered - 0.5) * 0.10, 0.0, 1.0);
            float steps = mix(3.0, 11.0, uDitherA.x);
            levels = floor(levels * steps + 0.3) / steps;
            float warm = neonWarmth(c);
            vec3 inkColor = neonPalette(levels, warm, rim);

            // Ripple traces: fine rows, with local displacement following
            // tonal surfaces and edge flow. No repeated overlay image.
            float waveAmp = 0.12 + 1.76 * uDitherB.y;
            float flow = waveAmp * (1.25 * sin(pixel.x * 0.12 + pixel.y * 0.027)
                       + 0.54 * sin(pixel.x * 0.27 - pixel.y * 0.031))
                       + 2.15 * light + 1.55 * rim;
            float phase = abs(fract((pixel.y + flow) / 4.2) - 0.5);
            float trace = 1.0 - smoothstep(0.105, 0.31, phase);
            float coverage = clamp((0.08 + signal * 1.06 + rim * 0.48)
                      * mix(0.35, 1.65, uDitherB.x), 0.0, 1.0);
            // All bright portions retain connected lines; in shadows,
            // Bayer threshold thins them into short bright dashes.
            float interrupted = step(ordered, coverage);
            float lines = trace * silhouette * interrupted;

            // Irregular star/dot field; stable spatial hash, absolutely no
            // stretched tiled static noise texture.
            vec2 dotPos = pixel / 3.6;
            vec2 cell = floor(dotPos);
            vec2 local = fract(dotPos);
            vec2 jitter = vec2(hash(cell + 4.7), hash(cell + 78.6));
            vec2 center = vec2(0.21) + 0.58 * jitter;
            float radius = mix(0.10, 0.27, hash(cell + 112.0));
            float sparkShape = 1.0 - smoothstep(radius * 0.5, radius + 0.12, length(local - center));
            float density = clamp((0.015 + signal * 0.57 + rim * 0.30)
                      * mix(0.20, 1.9, uDitherB.x), 0.0, 0.92);
            float specks = sparkShape * step(hash(cell + 19.1), density) * silhouette;

            float brighten = (0.24 + 1.85 * pow(signal, 0.65) + detail);
            vec3 neon = inkColor * (lines + specks * 1.18) * brighten;

            // Thin, inexpensive emulated neon emission around neighboring
            // bright traces, with a little warm golden ambient sparkle.
            float softLine = 1.0 - smoothstep(0.27, 0.50, phase);
            float ambient = smoothstep(0.12, 0.48, (light + luminance(xc) +
                luminance(xa) + luminance(yc) + luminance(ya)) * 0.2);
            float halo = (softLine * 0.26 + specks * 0.30) * ambient * silhouette;
            // Larger luminous shells follow the same waviness and local tone
            // as the bright lines; never a uniform fog on dark pixels.
            float coreGlow = exp(-pow(phase / 0.245, 2.0));
            float rimGlow = exp(-pow(phase / 0.50, 2.0));
            float luminousLine = clamp(signal * 0.73 + rim * 0.52, 0.0, 1.0);
            neon += inkColor * luminousLine * silhouette *
                (coreGlow * 0.47 + rimGlow * 0.23);
            neon += inkColor * halo * (0.46 + 1.16 * uStyle.y);
            neon += inkColor * smoothstep(0.28, 0.85, ambient) *
                 (0.021 + 0.13 * uStyle.y) * silhouette;
            // Beyond 100% increases emitted ink rather than extrapolating the
            // mix and generating negative / inverted pixel values.
            vec3 dithered = clamp(neon * (1.0 + 0.75 * max(amount - 1.0, 0.0)),
                                  0.0, 1.0);
            c = mix(c, dithered, min(amount, 1.0));
        }

        // Three concentric sample rings with staggered angles avoid the square lattice
        // of a widely spaced 5x5 kernel. Distances are in canonical image pixels.
        if (uStyle.y > .001) {
            float threshold=mix(.035,.82,clamp(uGlow.x,0.,1.));
            vec2 radius=uGlow.y/uSize;
            vec3 energy=.14*bloomSource(vTexCoord,threshold);
            for(int i=0;i<8;i++) {
                float a=float(i)*.78539816;
                vec2 inner=vec2(cos(a),sin(a))*.25;
                vec2 mid=vec2(cos(a+.39269908),sin(a+.39269908))*.58;
                vec2 outer=vec2(cos(a+.19634954),sin(a+.19634954));
                energy+=.045*bloomSource(vTexCoord+radius*inner,threshold);
                energy+=.04375*bloomSource(vTexCoord+radius*mid,threshold);
                energy+=.01875*bloomSource(vTexCoord+radius*outer,threshold);
            }
            vec3 scatter=energy*.90 + .13*sqrt(max(energy,vec3(0.)));
            c=1.0-(1.0-clamp(c,0.0,1.0))*exp(-uStyle.y*scatter);
        }
        if(uGrain.x>.001){
            vec2 p=vTexCoord*uSize/max(1.0,uGrain.y);
            vec2 cell=floor(p);vec2 f=fract(p);f=f*f*(3.0-2.0*f);
            float soft=mix(mix(hash(cell),hash(cell+vec2(1,0)),f.x),
                           mix(hash(cell+vec2(0,1)),hash(cell+vec2(1,1)),f.x),f.y);
            float mono=mix(soft,hash(cell+17.0),uGrain.z)-.5;
            vec3 rgb=vec3(mono);
            if(uGrain.w>.5)rgb=vec3(mono,hash(cell+vec2(81.7,27.2))-.5,hash(cell+vec2(51.3,117.8))-.5);
            float protection=.25+.75*sin(clamp(luminance(c),0.0,1.0)*3.14159);
            c=clamp(c+rgb*uGrain.x*.28*protection,0.0,1.0);
        }
        if(uDetail.x>.001){
            vec2 d=vec2(4.0)/uSize;
            vec3 avg=(straight(texture2D(uImage,vTexCoord+vec2(d.x,0)))+
                straight(texture2D(uImage,vTexCoord-vec2(d.x,0)))+
                straight(texture2D(uImage,vTexCoord+vec2(0,d.y)))+
                straight(texture2D(uImage,vTexCoord-vec2(0,d.y))))*.25;
            c=clamp(c+(straight(source)-avg)*uDetail.x*.8,0.0,1.0);
        }
        if(uStyle.x>.001 && uDitherMethod>0 && uDitherMethod<3){
            vec2 cell=floor((vTexCoord*uSize+(uDitherA.yz-.5)*uSize*.42)/exp2(uDitherA.w*4.0));
            float threshold=uDitherMethod==1?bayer4(cell):.5;
            float levels=floor(mix(3.0,11.0,uDitherA.x)+.5);
            vec3 q=clamp(c+(threshold-.5)/max(1.0,levels-1.0)+(uDitherB.x-.5)*.3,0.0,1.0);
            vec3 result=floor(q*(levels-1.0)+.5)/(levels-1.0);
            if(uDitherPalette==1)result=vec3(step(threshold,clamp(luminance(c)+(uDitherB.x-.5)*.6,0.0,1.0)));
            if(uDitherPalette==0){
                vec3 blue=vec3(.09,.23,1.0),orange=vec3(1.0,.45,.015),red=vec3(1.0,.025,.12);
                result=vec3(0.0);float best=dot(q,q);
                float dist=dot(q-blue,q-blue);if(dist<best){best=dist;result=blue;}
                dist=dot(q-orange,q-orange);if(dist<best){best=dist;result=orange;}
                dist=dot(q-red,q-red);if(dist<best){result=red;}
            }
            c=mix(c,result,min(1.0,uStyle.x));
        }

        // Analog film dust: multiscale fibers, hairline scratches, flecks,
        // translucent spots and grain. Fully deterministic at image coordinates.
        if (uFxA.z > 0.001) {
            vec2 px = vTexCoord*uSize;
            vec2 zone = floor(px/28.0);
            vec2 local = fract(px/28.0);
            vec2 jitter = vec2(hash(zone+vec2(19.7,3.4)),
                               hash(zone+vec2(8.9,74.1)));
            vec2 center = vec2(0.14)+0.72*jitter;
            vec2 dist = local-center;
            float theta = hash(zone+34.8)*6.2831853;
            vec2 axis = vec2(cos(theta),sin(theta));
            vec2 normal = vec2(-axis.y,axis.x);
            float along = dot(dist,axis);
            float across = dot(dist,normal);
            float size = mix(0.026,0.13,hash(zone+116.0));
            float flake = (1.0-smoothstep(size*0.45,size*1.3,length(dist))) *
                step(hash(zone+22.4),0.17+0.57*uFxA.z);
            // Variable-angle thin scratches, broken at random length.
            float fiberLength = mix(0.17,0.87,hash(zone+17.2));
            float line = (1.0-smoothstep(0.007,0.025,abs(across))) *
                (1.0-smoothstep(fiberLength*.55,fiberLength*.80,abs(along))) *
                step(0.955-0.080*uFxA.z,hash(zone+5.2));
            // Sparse soft pinholes and authentic circular emulsion marks.
            vec2 bigZone = floor(px/67.0);
            vec2 bigP = fract(px/67.0)-vec2(hash(bigZone+11.3),hash(bigZone+35.1));
            float rr=length(bigP);
            float ring = exp(-pow((rr-(0.13+hash(bigZone+7.4)*0.12))*43.0,2.0));
            ring *= step(0.88,hash(bigZone+87.2));
            float grain = hash(floor(px)+vec2(65.1,12.8))-0.5;
            float grainAmp=0.045*uFxA.z;
            float dirty = max(flake,line*0.64);
            float warm = hash(zone+92.9);
            vec3 dustInk = mix(vec3(0.09,0.055,0.08),
                               vec3(0.98,0.87,0.69),step(0.32,warm));
            c = mix(c,dustInk,clamp(dirty*uFxA.z*0.90,0.0,1.0));
            c += vec3(0.38,0.31,0.24)*ring*uFxA.z*0.24;
            c += grain*grainAmp;
            c=clamp(c,0.0,1.0);
        }

        // Dedicated analog-film layer. This is intentionally separate from
        // dust/grain sliders: a strong camera preset produces real, visible
        // emulsion texture even on otherwise clean imported photographs.
        if(uFilm.x>.001){
            vec2 px=floor(vTexCoord*uSize);
            float fine=hash(px+vec2(7.31,84.27))-.5;
            float mid=hash(floor(px*.54)+vec2(113.9,17.2))-.5;
            float rough=hash(floor(px*.21)+vec2(47.6,231.8))-.5;
            float emulsion=fine*.58+mid*.29+rough*.13;
            float exposure=clamp(luminance(c),0.0,1.0);
            float filmMask=.55+.45*sin(exposure*3.14159265);
            float power=(.13+.20*uFilm.x)*uFilm.x;
            vec3 noise=vec3(emulsion,
                emulsion*.92+mid*.08,emulsion*.83+rough*.17);
            c=clamp(c+noise*power*filmMask,0.0,1.0);
        }
        if(uFilm.z>.001){
            // Backscatter around a strong exposure. Isolate emitters before diffusion,
            // then favor the shadow side of the boundary and protect white centers.
            vec2 radius=vec2(3.0+6.0*uFilm.z)/uSize;
            float inner=0.,outer=0.;
            for(int i=0;i<8;i++){
                float angle=float(i)*.78539816;
                inner+=highlightSource(vTexCoord+.43*radius*vec2(cos(angle),sin(angle)));
                outer+=highlightSource(vTexCoord+radius*vec2(cos(angle+.39269908),sin(angle+.39269908)));
            }
            float exposure=highlightSource(vTexCoord);
            float fringe=max(0.,(inner*.68+outer*.32)*.125-exposure*.85);
            vec3 scatter=vec3(.97,.30,.09)*fringe*uFilm.z*.75;
            c+=scatter*(1.-clamp(c,0.,1.));
        }
        if(uFilm.w>.001){
            // Organic gate/film-edge light spill: feathered broad gradient,
            // different amber/magenta response at opposite corners.
            vec2 uv=vTexCoord;
            float flareA=exp(-pow(length((uv-vec2(.04,.12))
                /vec2(.33,.63)),2.0)*2.0);
            float flareB=exp(-pow(length((uv-vec2(.96,.88))
                /vec2(.57,.52)),2.0)*2.35);
            float a=flareA*uFilm.w*.31,b=flareB*uFilm.w*.23;
            c=clamp(c+(vec3(1.,.54,.19)*a+vec3(.91,.28,.49)*b)*(1.0-c),0.,1.);
        }

        // Edge detail replaces rotational blur: never rotate/move source pixels.
        if (uFxB.w > 0.001) {
            vec2 stepPx = vec2(max(1.0,uPatternScale)*1.35) / uSize;
            float hx = abs(luminance(straight(texture2D(uImage,
                clamp(vTexCoord+vec2(stepPx.x,0.0),vec2(0.0),vec2(1.0)))))
                -luminance(straight(texture2D(uImage,
                clamp(vTexCoord-vec2(stepPx.x,0.0),vec2(0.0),vec2(1.0))))));
            float hy = abs(luminance(straight(texture2D(uImage,
                clamp(vTexCoord+vec2(0.0,stepPx.y),vec2(0.0),vec2(1.0)))))
                -luminance(straight(texture2D(uImage,
                clamp(vTexCoord-vec2(0.0,stepPx.y),vec2(0.0),vec2(1.0))))));
            float line = clamp((hx+hy)*uFxB.w*0.58,0.0,0.90);
            c = clamp(c + vec3(line),0.0,1.0);
        }

        // Vinheta stays centered in source-image coordinates.
        if (uFxA.w > 0.001) {
            float edgeDistance = length((vTexCoord - 0.5) * 2.0);
            float falloff = smoothstep(0.35, 1.34, edgeDistance);
            c *= max(0.0,1.0 - 0.93 * uFxA.w * falloff);
        }

        // 01 • Vinyl / topographic concentric engraving.
        // All the knobs affect independent visible properties; this is
        // procedural artwork, not a still image laid over the photograph.
        if (uRingsA.x > 0.001) {
            vec2 center = vec2(uRingsA.w, uRingsB.x);
            vec2 pos=(vTexCoord-center)*uSize;
            float radius=length(pos);
            float angle=atan(pos.y,pos.x);
            float pitch=max(mix(7.0,37.0,uRingsA.y),2.8*uPatternScale);
            float width=max(mix(0.65,4.2,uRingsA.z),0.82*uPatternScale);
            // Subtle vinyl wobble, reduced for closely spaced rings.
            float relief=sin(angle*13.0+radius*.028)*uRingsB.y*1.05
                        +sin(angle*29.0-radius*.019)*uRingsB.y*.55;
            float ringDist=abs(mod(radius+relief+pitch*.5,pitch)-pitch*.5);
            float stroke=1.0-smoothstep(width*.42,width*.42+uPatternScale*.72,ringDist);
            vec2 flakeCell=floor(vTexCoord*uSize/vec2(7.0,13.0));
            float scratch=hash(flakeCell+vec2(29.7,10.2));
            float fineDust=hash(floor(vTexCoord*uSize)+vec2(1.9,81.7));
            // Random tiny breaks, dents and scratches as in pressed records.
            float wear=1.0-uRingsB.y*(
                step(.84,scratch)*.48+step(.961,fineDust)*.34);
            float illuminated=stroke*clamp(wear,0.0,1.0);
            vec3 ringInk=vec3(clamp(illuminated*(.94 + .68*max(uRingsA.x-1.0,0.0))
                 +fineDust*uRingsB.y*.018,0.0,1.0));
            c=mix(c,ringInk,min(uRingsA.x,1.0));
        }

        // 02 • Analog CRT: curved phosphor display / scan lines / black bezel.
        if (uCrtA.x > 0.001) {
            vec2 centered=vTexCoord*2.0-1.0;
            float curv=mix(.0,.25,uCrtA.w);
            vec2 barrel=centered*(1.0+curv*dot(centered,centered));
            vec2 tubeUv=barrel*.5+.5;
            float bezelDist=max(abs(barrel.x)/.89,abs(barrel.y)/.90);
            float feather=mix(.038,.105,uCrtA.z);
            float tubeMask=1.0-smoothstep(1.0-feather,1.0+feather,bezelDist);
            // Row spacing refers to image coordinates and avoids preview moire.
            float scanPitch=max(mix(2.8,12.0,uCrtA.y),uPatternScale*2.4);
            float scanPhase=fract(tubeUv.y*uSize.y/scanPitch);
            float line=1.0-smoothstep(.07,.07+mix(.15,.44,uCrtA.z),
                                      abs(scanPhase-.40));
            float luminanceInput=luminance(straight(texture2D(uImage,
                 clamp(tubeUv,vec2(.0),vec2(1.0)))));
            float signal=clamp(.51 + (luminanceInput-.5)*.77,0.0,1.0);
            float scan=signal*(.19+.93*line);
            float fineGrain=hash(floor(tubeUv*uSize/2.0)+vec2(31.2,78.1))-.5;
            scan=clamp(scan+fineGrain*.038,0.0,1.0);
            vec3 phosphor=mix(vec3(.72,.78,.85),vec3(.90,.82,.96),uCrtB.y);
            vec3 tube=phosphor*scan;
            float corners=pow(clamp(1.0-max(abs(barrel.x),abs(barrel.y))*.72,0.0,1.0),
                              mix(0.3,2.2,uCrtB.x));
            tube*=tubeUv.x>0.0&&tubeUv.x<1.0&&tubeUv.y>0.0&&tubeUv.y<1.0?
                  corners*tubeMask : 0.0;
            c=mix(c,clamp(tube*(1.0+max(0.0,uCrtA.x-1.0)*0.82),0.0,1.0),min(uCrtA.x,1.0));
        }

        // 03 • Distorted monochrome signal: band-limited analog tape tearing.
        if (uGlitchA.x > 0.001) {
            vec2 pixel=vTexCoord*uSize;
            float band=max(mix(2.0,27.0,uGlitchA.y),uPatternScale*2.0);
            vec2 stripe=floor(vec2(pixel.y/band,0.0));
            float scramble=hash(stripe+vec2(7.3,5.7));
            float wave=sin(pixel.y*.14+sin(pixel.y*.031)*6.0);
            float interruption=step(1.0-uGlitchA.w*.74,scramble);
            float offset=(wave*.24+interruption*(scramble-.45)*2.0)
                         *uGlitchA.z*uSize.x*.12;
            vec2 warped=clamp(vTexCoord+vec2(offset/uSize.x,0.0),
                               vec2(0.0),vec2(1.0));
            vec3 shifted=straight(texture2D(uImage,warped));
            float lumin=luminance(shifted);
            // Sobel-lite contrast creates high frequency contour stacks.
            vec2 dir=vec2(max(1.0,uPatternScale)*2.0/uSize.x,0.0);
            float edge=abs(luminance(straight(texture2D(uImage,
                           clamp(warped+dir,vec2(.0),vec2(1.0)))))
                     -luminance(straight(texture2D(uImage,
                           clamp(warped-dir,vec2(.0),vec2(1.0))))));
            float ripple=sin(pixel.y/max(1.5,uPatternScale*1.8)*3.14159
                             +wave*1.45)*.12;
            float contrast=clamp((lumin-.5)*(2.7+1.4*max(uGlitchA.x-1.0,0.0))
                           +.5+edge*1.55+ripple,0.0,1.0);
            float threshold=hash(floor(pixel/vec2(2.0,3.0)))*
                            uGlitchB.x*.24-.12*uGlitchB.x;
            float monochrome=smoothstep(.43+threshold,.57+threshold,contrast);
            float dropout=step(1.0-uGlitchA.w*.25,
                 hash(stripe+vec2(81.1,22.9)));
            monochrome=mix(monochrome,1.0-monochrome,dropout*.68);
            float staticNoise=hash(floor(pixel)+vec2(71.6,16.2))-.5;
            vec3 signalBW=vec3(clamp(monochrome+staticNoise*uGlitchB.x*.34,0.0,1.0));
            vec3 glitchColor=mix(shifted,signalBW,uGlitchB.y);
            c=mix(c,glitchColor,min(uGlitchA.x,1.0));
        }

        // Print styles are rendered after the legacy effects, from the graded source.
        if(uStyle.x>.001 && uDitherMethod>=3){
            vec3 printColor;
            if(uDitherMethod==3)printColor=spotiPrint();
            else if(uDitherMethod==4)printColor=ledMatrixPrint();
            else printColor=halftonePrint();
            c=mix(c,printColor,min(1.0,uStyle.x));
        }

        // Full character art, not a text file or an overlay of raw pixels:
        // each image-space cell chooses a real glyph from the GPU atlas using
        // a locally averaged luminance. Every fragment in the cell uses the
        // same character and therefore draws complete, stable letterforms.
        if (uAsciiEnabled) {
            float columns = mix(24.0, 110.0, uAsciiA.x);
            // Monospaced characters are taller than wide; preserve their
            // physical proportions regardless of the source image ratio.
            vec2 gridCount = vec2(columns,
                max(1.0, columns * uSize.y / max(1.0, uSize.x) / 1.36));
            vec2 cell = floor(vTexCoord * gridCount);
            vec2 cellCenter = (cell + 0.5) / gridCount;
            vec2 delta = 0.23 / gridCount;
            vec3 sampleColor = straight(texture2D(uImage,
                clamp(cellCenter, vec2(0.0), vec2(1.0))));
            float light = (
                luminance(straight(texture2D(uImage,clamp(cellCenter+vec2(-delta.x,-delta.y),vec2(0.0),vec2(1.0)))))
              + luminance(straight(texture2D(uImage,clamp(cellCenter+vec2( delta.x,-delta.y),vec2(0.0),vec2(1.0)))))
              + luminance(straight(texture2D(uImage,clamp(cellCenter+vec2(-delta.x, delta.y),vec2(0.0),vec2(1.0)))))
              + luminance(straight(texture2D(uImage,clamp(cellCenter+vec2( delta.x, delta.y),vec2(0.0),vec2(1.0)))))
            ) * 0.25;
            light = clamp((light - 0.5) * mix(0.65, 3.0, uAsciiA.y)
                + 0.5 + (uAsciiA.z-0.5)*1.1 - uAsciiA.w*0.38, 0.0, 1.0);
            float glyphIndex = floor(light * 15.999);
            vec2 local = fract(vTexCoord * gridCount);
            float glyphScale = mix(0.68, 1.20, uAsciiB.y)
                * mix(1.0, 0.58, uAsciiB.x);
            vec2 glyphUv = (local - 0.5) / glyphScale + 0.5;
            vec2 inBounds = step(vec2(0.0), glyphUv)
                          * step(glyphUv, vec2(1.0));
            float row = uAsciiSymbols ? 1.0 : 0.0;
            vec2 atlasUv = (vec2(glyphIndex, row) + clamp(glyphUv,0.0,1.0))
                / vec2(16.0, 2.0);
            float ink = texture2D(uGlyphs, atlasUv).a * inBounds.x * inBounds.y;
            // Black paper by default, white glyphs like the supplied reference.
            vec3 glyphColor = uAsciiColored ?
                clamp(sampleColor * 1.35 + 0.12, 0.0, 1.0) : vec3(1.0);
            if (uAsciiDither) {
                // One color per complete glyph: blue in cool areas, red/orange
                // in warm areas. Reuse Dither's palette with no per-pixel rim.
                glyphColor = neonPalette(light, neonWarmth(sampleColor), 0.0);
            }
            c = glyphColor * ink;
        }

        if (uInvert) c = 1.0 - c;
    }

    // ASCII is a fully rasterized photo with an opaque black/white paper
    // background, including when the original input had transparent pixels.
    float outputAlpha = uOriginal?source.a:uAsciiEnabled?1.0:mix(source.a,1.0,uDitherMethod>=3?min(1.0,uStyle.x):0.0);
    if (uExport) {
        gl_FragColor = vec4(outputAlpha > 0.0001 ? c : vec3(0.0), outputAlpha);
    } else {
        float grid = mod(floor(gl_FragCoord.x / 16.0) + floor(gl_FragCoord.y / 16.0), 2.0);
        vec3 background = mix(vec3(0.065, 0.065, 0.08), vec3(0.11, 0.11, 0.13), grid);
        gl_FragColor = vec4(mix(background, c, outputAlpha), 1.0);
    }
}
