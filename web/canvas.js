export const formats = {
  square: ['Kare',1080,1080], story: ['Hikâye',1080,1920], wide: ['Geniş',1920,1080],
  portrait: ['Dikey A4',2480,3508], landscape: ['Yatay A4',3508,2480], stamp: ['Pul · A4',2480,3508]
};
export const clamp = (n,min,max) => Math.max(min,Math.min(max,n));
export function frames(state,images) {
  const {photos,layout,format,seed}=state;
  const [,W,H]=formats[format], n=photos.length;
  let random=seed;
  function split(count,x,y,w,h){
    if(count<=1) return [[x,y,w,h]];
    random=(Math.imul(random,1664525)+1013904223)>>>0;
    const first=Math.floor(count/2), f=first/count+(random/2**32-.5)*.16;
    return w*W>=h*H
      ? [...split(first,x,y,w*f,h),...split(count-first,x+w*f,y,w*(1-f),h)]
      : [...split(first,x,y,w,h*f),...split(count-first,x,y+h*f,w,h*(1-f))];
  }
  const tiles=layout==='random'?split(n,0,0,1,1):[];
  return photos.map((p,i)=>{
    if(format==='stamp') return [(14.5+i%6*31)/210,(11+Math.floor(i/6)*35)/297,26/210,30/297];
    if(layout==='free'){
      const img=images.get(p.id), ratio=img.width*(1-p.left-p.right)/(img.height*(1-p.top-p.bottom));
      const w=Math.min(1,ratio*H/W)*p.size,h=w*W/H/ratio;
      return [p.cx-w/2,p.cy-h/2,w,h];
    }
    let rect;
    if(layout==='random') rect=tiles[i];
    else if(n>1 && layout==='left') rect=i?[.6,(i-1)/(n-1),.4,1/(n-1)]:[0,0,.6,1];
    else if(n>1 && layout==='top') rect=i?[(i-1)/(n-1),.6,1/(n-1),.4]:[0,0,1,.6];
    else if(n>1 && layout==='film') rect=i===n-1?[0,.28,1,.72]:[i/(n-1),0,1/(n-1),.28];
    else {
      const cols=layout==='row'?n:layout==='column'?1:Math.ceil(Math.sqrt(n)), rows=Math.ceil(n/cols);
      rect=(layout==='grid' && p.frame)||[i%cols/cols,Math.floor(i/cols)/rows,1/cols,1/rows];
    }
    const [x,y,w,h]=rect, dx=Math.min(w/4,state.gap/200),dy=Math.min(h/4,state.gap/200);
    return [x+dx,y+dy,w-2*dx,h-2*dy];
  });
}
function cover(ctx,img,x,y,w,h,photo={}){
  const {left=0,right=0,top=0,bottom=0,zoom=1,x:px=.5,y:py=.5}=photo;
  const sw=img.width*(1-left-right),sh=img.height*(1-top-bottom);
  const scale=Math.max(w/sw,h/sh)*zoom;
  ctx.drawImage(img,img.width*left+(sw-w/scale)*px,img.height*top+(sh-h/scale)*py,w/scale,h/scale,x,y,w,h);
}
export function draw(canvas,state,images,selected=-1,preview=false){
  const [,W,H]=formats[state.format], scale=preview?Math.min(1,1200/Math.max(W,H)):1;
  const w=Math.round(W*scale),h=Math.round(H*scale);
  if(canvas.width!==w || canvas.height!==h){canvas.width=w;canvas.height=h;}
  const ctx=canvas.getContext('2d');
  ctx.fillStyle=state.bg;ctx.fillRect(0,0,w,h);
  if(state.background){
    const img=images.get(state.background),blur=(state.blur||0)/100*Math.min(w,h)*.05;
    if(blur>0){
      const pad=Math.ceil(blur*2.5);
      ctx.save();ctx.beginPath();ctx.rect(0,0,w,h);ctx.clip();
      ctx.filter=`blur(${blur}px)`;cover(ctx,img,-pad,-pad,w+pad*2,h+pad*2);ctx.restore();
    }else cover(ctx,img,0,0,w,h);
  }
  const boxes=frames(state,images);
  const order=state.photos.map((p,i)=>i);
  if(state.layout==='grid' && state.format!=='stamp') order.sort((a,b)=>state.photos[a].layer-state.photos[b].layer);
  for(const i of order){
    const photo=state.photos[i], [x,y,width,height]=boxes[i].map((v,k)=>v*(k%2?h:w));
    const free=state.layout==='free' && state.format!=='stamp';
    cover(ctx,images.get(photo.id),x,y,width,height,free?{...photo,zoom:1}: {...photo,left:0,right:0,top:0,bottom:0});
    const border=Math.min(width,height)*state.border/100;
    if(border){ctx.strokeStyle=state.ink;ctx.lineWidth=border;ctx.strokeRect(x+border/2,y+border/2,width-border,height-border);}
    if(preview && state.format==='stamp'){
      ctx.save();ctx.setLineDash([5,4]);ctx.strokeStyle='#888';ctx.lineWidth=1;
      ctx.strokeRect(x+width*2.5/26,y+height*2.5/30,width*21/26,height*25/30);ctx.restore();
    }
  }
  if(preview && boxes[selected]){
    const [x,y,a,b]=boxes[selected];
    ctx.strokeStyle='#ac4769';ctx.lineWidth=3;ctx.strokeRect(x*w+1,y*h+1,a*w-2,b*h-2);
  }
  return order.map(i=>({i,rect:boxes[i]}));
}
