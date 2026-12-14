#version 330
#extension GL_ARB_separate_shader_objects : require

layout(std140) uniform DynamicTransforms {
    mat4 ModelViewMat;
    mat4 TextureMat;
    vec4 ColorModulator;
    vec3 ModelOffset;
};
layout(std140) uniform Projection { mat4 ProjMat; };

layout(std140) uniform AetherView {
    vec4 transform;
    vec4 offsetSize;
};
layout(location=0) in vec4 Box;
layout(location=1) in vec4 Region;
layout(location=2) in vec4 StartColor;
layout(location=3) in vec4 EndColor;
layout(location=4) in float Tag;
layout(location=5) in vec4 ClipBox;
layout(location=6) in vec2 ClipStyle;
layout(location=4) out vec2 local;
layout(location=5) flat out vec4 clipBounds;
layout(location=6) flat out vec2 clipStyle;
layout(location=0) out vec2 uv;
layout(location=1) out vec4 tint;
layout(location=2) flat out vec4 shapeData;
layout(location=3) flat out vec3 args;

void main() {
    vec2 corner=vec2(gl_VertexIndex&1,(gl_VertexIndex>>1)&1);
    local=mix(Box.xy,Box.zw,corner);
    clipBounds=ClipBox;
    clipStyle=ClipStyle;
    vec2 pos=mat2(transform.xy,transform.zw)*local+offsetSize.xy;
    gl_Position=ProjMat*ModelViewMat*vec4(pos,0.0,1.0);
    vec2 UV0=mix(Region.xy,Region.zw,corner);
    float tag=Tag;
    tint=mix(StartColor,EndColor,floor(tag/1048576.0)==10.0?corner.x:corner.y)*ColorModulator;
    args = vec3(floor(tag/1048576.0), mod(floor(tag/1024.0),1024.0)*0.25, mod(tag,1024.0));
    vec2 fields=floor(UV0/4096.0);
    shapeData=vec4(fields*.5,0.0,0.0);
    if(args.x==9.0 || args.x==11.0) {
        vec2 turns=(fields*32.0+vec2(floor(args.z/32.0),mod(args.z,32.0)))/131071.0;
        vec2 angles=turns*6.28318530718;
        shapeData=vec4(-cos(angles.x),-sin(angles.x),cos(angles.y),sin(angles.y));
        args.y*=4.0/1023.0;
        args.z=turns.y-turns.x;
    }
    uv = (args.x==0.0 || args.x==6.0) ? UV0 : mod(UV0,4096.0)/4095.0;
}
