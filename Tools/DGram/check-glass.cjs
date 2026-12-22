const fs=require('node:fs'),assert=require('node:assert/strict');
// From repository root, pass a local unpacked canvaskit-wasm@0.40.0 bin folder.
// Nothing is downloaded or uploaded by this test.
const path=require('node:path');
const folder=path.resolve(process.argv[2]||'node_modules/canvaskit-wasm/bin');
const setup=require(path.join(folder,'canvaskit.js'));
(async()=>{
const sk=await setup({wasmBinary:fs.readFileSync(path.join(folder,'canvaskit.wasm'))});
const program=fs.readFileSync('TMessagesProj/src/main/java/org/telegram/ui/DGramLiquidBar.java','utf8').split('String PROGRAM=')[1].split('private final android.graphics.RuntimeShader')[0].match(/"[^"]*"/g).map(JSON.parse).join('');
let why='';
const e=sk.RuntimeEffect.Make(program,msg=>why+=msg);
assert.ok(e,why);
assert.equal(e.getUniformFloatCount(),11);
const w=360,h=78;
const surface=sk.MakeSurface(w,h);
const c=surface.getCanvas();
const paint=new sk.Paint();
for(let i=0;i<w;i+=4){
paint.setColor(sk.Color(i%12?100:255,Math.round(i*255/w),i%24?70:240,1));c.drawRect(sk.XYWHRect(i,0,4,h),paint);
}
const orig=surface.makeImageSnapshot();
const src=orig.makeShaderOptions(sk.TileMode.Clamp,sk.TileMode.Clamp,sk.FilterMode.Linear,sk.MipmapMode.None);
const info={width:w,height:h,colorType:sk.ColorType.RGBA_8888,alphaType:sk.AlphaType.Unpremul,colorSpace:sk.ColorSpace.SRGB};
const raw=orig.readPixels(0,0,info);
for(const pressure of [0,1,1.15])for(const cx of [62,180,298])for(const [name,fx] of Object.entries({off:[0,0,0,0],refraction:[.75,0,0,0],zoom:[0,.7,0,0],glint:[0,0,1,0],blur:[0,0,0,2.6],dispersion:[0,0,0,0],all:[.56,.42,.68,1.3]})){
const shader=e.makeShaderWithChildren([cx,39,55,30,...fx,27,pressure,name==='dispersion'||name==='all'?1:0],[src]);paint.setShader(shader);
c.clear(sk.TRANSPARENT);c.drawPaint(paint);
const frame=surface.makeImageSnapshot();const out=frame.readPixels(0,0,info);let changed=0,outside=0;
for(let p=0;p<raw.length;p+=4){
const x=(p/4)%w,y=Math.floor(p/(4*w));
if(Math.max(...[0,1,2,3].map(j=>Math.abs(out[p+j]-raw[p+j])))>1){
changed++;const dx=Math.max(Math.abs(x+.5-cx)-28,0),dy=Math.max(Math.abs(y+.5-39)-3,0);
if(dx*dx+dy*dy>=27*27)outside++;
}}
assert.equal(outside,0,name);if(name==='off')assert.equal(changed,0);else assert.ok(changed>10,name);
console.log(JSON.stringify({pressure,cx,name,changed,outside}));frame.delete();shader.delete();
}
})().catch(err=>{console.error(String(err));process.exitCode=1});
