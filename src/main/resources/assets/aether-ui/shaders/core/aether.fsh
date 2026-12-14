#version 330
#extension GL_ARB_separate_shader_objects : require
layout(std140) uniform AetherView {
    vec4 transform;
    vec4 offsetSize;
};
uniform sampler2D Sampler0;
uniform sampler2D ImagePage;
uniform sampler2D MaskPage;
uniform sampler2D WorldPage;
layout(location=4) in vec2 local;
layout(location=5) flat in vec4 clipBounds;
layout(location=6) flat in vec2 clipStyle;
layout(location=0) in vec2 uv;
layout(location=1) in vec4 tint;
layout(location=2) flat in vec4 shapeData;
layout(location=3) flat in vec3 args;
layout(location=0) out vec4 result;

float median3(vec3 v) { return max(min(v.r,v.g), min(max(v.r,v.g),v.b)); }
float rounded(vec2 p, vec2 halfSize, float r) {
    vec2 d=abs(p)-halfSize+r;
    return length(max(d,vec2(0))) + min(max(d.x,d.y),0.0)-r;
}
float coverage(float d) { return clamp(0.5-d/max(fwidth(d),0.0001),0.0,1.0); }

// Two radial half-planes avoid differentiating atan at the twelve o'clock seam.
float ringCoverage(vec2 p,float width,float span,bool separate) {
    float pixel=max(length(dFdx(p)),length(dFdy(p)));
    float radial=abs(length(p)-(1.0-.5*width))-.5*width;
    float d=radial;
    if(span<1.0) {
        vec2 side=vec2(dot(shapeData.xy,p),dot(shapeData.zw,p));
        float edge=span>.5 ? min(side.x,side.y) : max(side.x,side.y);
        float halfArc=3.14159265*span*(1.0-width);
        float gap=separate ? min(.037*width,.12*halfArc) : 0.0;
        float corner=separate ? min(.15*width,.65*(halfArc-gap)) : 0.0;
        vec2 q=vec2(radial,edge+gap)+corner;
        d=length(max(q,vec2(0)))+min(max(q.x,q.y),0.0)-corner;
        // A subpixel wedge covers only part of the pixel even on its centreline.
        if(span<.25) d=max(d,.5*pixel-(6.2831853*span*length(p)-2.0*gap));
    }
    return clamp(.5-d/max(pixel,1e-7),0.0,1.0);
}

vec3 blur(float radius) {
    vec2 center=gl_FragCoord.xy/offsetSize.zw;
    vec2 d=vec2(.43*radius)/offsetSize.zw;
    vec2 flip=vec2(d.x,-d.y);
    vec3 s=texture(WorldPage,center+d).rgb+texture(WorldPage,center-d).rgb;
    s+=texture(WorldPage,center+flip).rgb+texture(WorldPage,center-flip).rgb;
    return .125*s+.5*texture(WorldPage,center).rgb;
}
void main() {
    int kind = int(args.x);
    float r = args.y;
    float param = args.z;
    vec4 color=tint;
    if (kind==0) {
        vec4 dist=texture(Sampler0,uv);
        vec2 pxRange = vec2(8.0)/vec2(textureSize(Sampler0,0));
        float scale=max(1.0,0.5*dot(pxRange,1.0/max(fwidth(uv),vec2(1e-7))));
        // MTSDF alpha is a true signed distance, useful for subpixel-sized corners.
        float d=mix(dist.a,median3(dist.rgb),smoothstep(1.0,2.5,scale));
        color.a*=clamp((d-0.5)*scale+0.52,0.0,1.0);
    } else if (kind==6) {
        color*=texture(ImagePage,uv);
    } else if (kind==12) {
        float edge=mix(r*4.0,param,uv.x)/1023.0;
        color.a*=coverage(edge-uv.y);
    } else if (kind==9 || kind==11) {
        color.a*=ringCoverage((uv-.5)*2.08,r,param,kind==11);
    } else {
        vec2 extent=shapeData.xy;
        vec2 p=(uv-.5)*extent;
        float d=rounded(p,extent*.5,r);
        if (kind==2) d=abs(d+param/16.0)-param/16.0;
        if (kind==3) {
            float softness=max(param*.25,0.25);
            float sd=rounded(p,extent*.5-2.0*softness,r);
            color.a*=1.0-smoothstep(-1.7*softness,1.95*softness,sd);
        } else if (kind==4) {
            float a=max(0.0,1.0-length(uv*2.0-1.0));
            color.a*=a*a;
        } else {
            if (kind==5) {
                float wave=.5+.5*sin(6.283185*(uv.x*.85+uv.y*.25-param/1024.0));
                color.rgb=mix(color.rgb,vec3(1.0,.83,1.0),.45*pow(wave,4.0));
            } else if (kind==7) {
                vec2 v=max(vec2(0.0),extent*.5-r);
                if (param>0.0) v.y=-v.y;
                d=length(p-v*clamp(dot(p,v)/max(dot(v,v),.00001),-1.0,1.0))-r;
            } else if (kind==8) {
                vec3 base=blur(param*.25);
                color.rgb=mix(base,color.rgb,color.a)+.05*(1.0-uv.y);
                color.a=1.0;
            }
            color.a*=coverage(d);
        }
    }
    color.a*=clipStyle.y;
    if(clipStyle.x<0.0)color.a*=texture(MaskPage,(local-clipBounds.xy)/clipBounds.zw).a;
    else if(clipStyle.x>0.0)color.a*=coverage(rounded(local-clipBounds.xy-clipBounds.zw*.5,clipBounds.zw*.5,clipStyle.x));
    if (color.a<.001) discard;
    result=color;
}
