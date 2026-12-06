float held = clamp({i0}, 0.0, float({p0}) - 1.0);
float stepped = floor(held + 0.5);
{o0} = (stepped + 0.5) / float({p0});
{o1} = stepped;
