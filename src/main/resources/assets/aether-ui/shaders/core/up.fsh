#version 330
#extension GL_ARB_separate_shader_objects : require
uniform sampler2D Source;
layout(location=0) in vec2 uv;
layout(location=0) out vec4 result;
void main(){
    vec2 p=1.0/vec2(textureSize(Source,0));
    p*=.75;
    vec3 s=texture(Source,uv+vec2(p.x*2,0)).rgb+texture(Source,uv-vec2(p.x*2,0)).rgb;
    s+=texture(Source,uv+vec2(0,p.y*2)).rgb+texture(Source,uv-vec2(0,p.y*2)).rgb;
    s+=2.0*(texture(Source,uv+p).rgb+texture(Source,uv-p).rgb);
    s+=2.0*(texture(Source,uv+vec2(p.x,-p.y)).rgb+texture(Source,uv+vec2(-p.x,p.y)).rgb);
    result=vec4(s/12.0,1.0);
}
