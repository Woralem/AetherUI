#version 330
#extension GL_ARB_separate_shader_objects : require
uniform sampler2D Source;
layout(location=0) in vec2 uv;
layout(location=0) out vec4 result;
void main(){
    vec2 p=1.0/vec2(textureSize(Source,0));
    vec3 s=texture(Source,uv).rgb*4.0;
    s+=texture(Source,uv+p).rgb+texture(Source,uv-p).rgb;
    s+=texture(Source,uv+vec2(p.x,-p.y)).rgb+texture(Source,uv+vec2(-p.x,p.y)).rgb;
    result=vec4(s*.125,1.0);
}
