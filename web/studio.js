import {formats,clamp,draw} from './canvas.js';
import {load,save} from './storage.js';

const $=id=>document.getElementById(id);
const preview=$('preview'), images=new Map(), blobs=new Map();
const past=[],future=[];
const blank=()=>({format:'square',layout:'grid',photos:[],bg:'#ffffff',background:null,blur:0,gap:0,border:0,ink:'#ffffff',seed:123});
let state=blank(),selected=-1,swapFrom=null,boxes=[],revision=0;
const current=()=>state.photos[selected];
const stamp=()=>state.format==='stamp';
const free=()=>!stamp() && state.layout==='free';
const note=text=>{$('status').textContent=text;};
function store(){
  const version=++revision;
  const needed=new Set([state.background,...state.photos.map(p=>p.id)].filter(Boolean));
  const assets=[...needed].filter(id=>blobs.has(id)).map(id=>[id,blobs.get(id)]);
  save(structuredClone(state),assets).then(()=>{
    for(const [id] of assets) blobs.delete(id);
    if(version===revision) note('Taslak bu cihazda kaydedildi.');
  }).catch(()=>note('Taslak kaydedilemedi. Kolajını indirerek saklayabilirsin.'));
}
function record(before){
  past.push(before);if(past.length>30) past.shift();
  future.length=0;swapFrom=null;store();render();
}
function change(fn){const before=structuredClone(state);fn();record(before);}
function navigate(from,to){
  if(!from.length)return;
  to.push(state);state=from.pop();swapFrom=null;store();render();
}
$('undo').onclick=()=>navigate(past,future);
$('redo').onclick=()=>navigate(future,past);
function openEditor(){
  $('home').hidden=true;
  $('editor').hidden=false;
  $('resume').hidden=false;
  render();
  $('studio-title').focus();
}
$('resume').onclick=openEditor;
for(const [key,[title,width,height]] of Object.entries(formats)){
  $('format').add(new Option(title,key));
  const card=document.createElement('button');
  card.className='format-card';
  card.dataset.format=key;
  const sample=document.createElement('span');
  sample.className='paper-sample';
  sample.setAttribute('aria-hidden','true');
  sample.style.aspectRatio=`${width} / ${height}`;
  sample.style.width=`${Math.min(1,width/height)*44}%`;
  const name=document.createElement('strong');
  name.textContent=title;
  const dimensions=document.createElement('span');
  dimensions.textContent=`${width} × ${height} px`;
  card.append(sample,name,dimensions);
  card.onclick=()=>{
    if((state.photos.length || state.background) && !confirm('Yeni tuval son taslağın yerini alacak. Devam edilsin mi?'))return;
    state={...blank(),format:key};
    selected=-1;past.length=future.length=0;swapFrom=null;
    store();openEditor();
  };
  $('format-cards').append(card);
}
const layouts={grid:'Izgara',free:'Serbest',row:'Yan yana',column:'Alt alta',left:'Solda vurgu',top:'Üstte vurgu',film:'Film şeridi',random:'Rastgele düzen',stamp:'Pul  ·  6 × 8'};
for(const [key,title] of Object.entries(layouts)) $('layout').add(new Option(title,key));
$('layout').lastElementChild.disabled=true;
$('format').onchange=()=>{
  if($('format').value==='stamp' && state.photos.length>48){note('Pul tuvali en fazla 48 fotoğraf alır.');render();return;}
  change(()=>state.format=$('format').value);
};
$('layout').onchange=()=>change(()=>state.layout=$('layout').value);
$('shuffle').onclick=()=>change(()=>state.seed=Math.floor(Math.random()*2**32));
$('fresh').onclick=()=>{
  $('editor').hidden=true;
  $('home').hidden=false;
  $('home-title').focus();
};
function pick(i){
  if(swapFrom!==null && swapFrom!==i){
    change(()=>{[state.photos[i],state.photos[swapFrom]]=[state.photos[swapFrom],state.photos[i]];selected=i;});return;
  }
  selected=i;render();
}
function range(group,key,title,max,callback){
  const label=document.createElement('label'),input=document.createElement('input');
  label.textContent=title;input.id=key;input.type='range';input.min=0;input.max=max;input.step='.01';
  input.onchange=()=>change(()=>callback(Number(input.value)));
  label.append(input);$(group).append(label);
}
for(const [key,title] of Object.entries({left:'Soldan kırp',right:'Sağdan kırp',top:'Üstten kırp',bottom:'Alttan kırp'})){
  range('crop',key,title,.9,v=>current()[key]=v);
}
function setEdge(k,value){
  const [x,y,w,h]=rawFrame(), ends=[x,y,x+w,y+h];
  const minimum=Math.min(.06,k%2?h:w);
  ends[k]=k<2?clamp(value,0,ends[k+2]-minimum):clamp(value,ends[k-2]+minimum,1);
  current().frame=[ends[0],ends[1],ends[2]-ends[0],ends[3]-ends[1]];
  current().layer=Math.max(...state.photos.map(p=>p.layer));
  if(state.photos.some(p=>p!==current() && p.layer===current().layer))current().layer++;
}
for(const [k,title] of ['Sol kenar','Üst kenar','Sağ kenar','Alt kenar'].entries()){
  range('resize','edge'+k,title,1,v=>setEdge(k,v));
  $('edge'+k).step='any';
}
function rawFrame(){
  if(current().frame)return current().frame;
  const cols=Math.ceil(Math.sqrt(state.photos.length)),rows=Math.ceil(state.photos.length/cols);
  return [selected%cols/cols,Math.floor(selected/cols)/rows,1/cols,1/rows];
}
let handles=[];
function paint(){
  boxes=draw(preview,state,images,selected,true);
  handles=[];
  if(state.layout!=='grid' || stamp() || state.photos.length<2 || swapFrom!==null)return;
  const {width,height}=preview.getBoundingClientRect();
  if(!width || !height)return;
  const box=boxes.find(b=>b.i===selected);
  if(!box)return;
  const [x,y,w,h]=box.rect;
  const left=x*width,right=(x+w)*width,top=y*height,bottom=(y+h)*height;
  const midX=(left+right)/2,midY=(top+bottom)/2;
  handles=[[left,midY],[midX,top],[right,midY],[midX,bottom]].map(([a,b])=>[clamp(a,6,width-6),clamp(b,6,height-6)]);
  const ctx=preview.getContext('2d');
  ctx.save();ctx.scale(preview.width/width,preview.height/height);
  ctx.lineWidth=2;ctx.strokeStyle='white';ctx.strokeRect(left+1,top+1,right-left-2,bottom-top-2);
  handles.forEach(([cx,cy],k)=>{
    const vertical=k%2===0, w=vertical?10:32,h=vertical?32:10;
    ctx.beginPath();ctx.roundRect(cx-w/2,cy-h/2,w,h,5);
    ctx.fillStyle=gesture?.edge===k?'#f4c8d6':'white';ctx.fill();
    ctx.lineWidth=1.5;ctx.strokeStyle='#493944';ctx.stroke();
    ctx.beginPath();ctx.moveTo(cx-(vertical?0:5),cy-(vertical?5:0));
    ctx.lineTo(cx+(vertical?0:5),cy+(vertical?5:0));ctx.stroke();
  });
  ctx.restore();
}
function render(){
  selected=clamp(selected,state.photos.length?0:-1,state.photos.length-1);
  paint();
  const [name,w,h]=formats[state.format];
  $('dimensions').textContent=`${name} · ${w} × ${h} px`;
  $('count').textContent=`${state.photos.length}${stamp()?' / 48':''} fotoğraf`;
  $('edge-hint').hidden=stamp() || state.layout!=='grid' || state.photos.length<2 || swapFrom!==null;
  $('format').value=state.format;$('layout').value=stamp()?'stamp':state.layout;
  $('layout').disabled=stamp();$('shuffle').hidden=stamp() || state.layout!=='random';
  $('gap').disabled=stamp() || free();
  for(const key of ['gap','border','bg','ink']) $(key).value=state[key];
  $('blur').value=state.blur??0;$('blur').disabled=!state.background;
  $('clearBg').hidden=!state.background;
  $('undo').disabled=!past.length;$('redo').disabled=!future.length;
  $('pdf').hidden=!['portrait','stamp','landscape'].includes(state.format);
  $('empty').hidden=!!state.photos.length || !!state.background;
  $('pdf').disabled=$('png').disabled=!state.photos.length && !state.background;
  $('add').disabled=stamp() && state.photos.length>=48;
  $('editing').hidden=!current();$('crop').hidden=!free();$('resize').hidden=stamp() || state.layout!=='grid';
  $('thumbs').replaceChildren(...state.photos.map((p,i)=>{
    const button=document.createElement('button'), img=new Image();img.src=images.get(p.id).src;
    img.alt=`Fotoğraf ${i+1}`;button.setAttribute('aria-pressed',i===selected);button.onclick=()=>pick(i);button.append(img);return button;
  }));
  if(!current())return;
  $('swap').disabled=state.photos.length<2;$('swap').textContent=swapFrom===null?'Takas':'Takası iptal et';
  $('zoom').min=free()?.1:1;
  for(const [id,key] of photoControls()) $(id).value=current()[key];
  for(const [key,other] of [['left','right'],['right','left'],['top','bottom'],['bottom','top']]){
    $(key).max=.95-current()[other];$(key).value=current()[key];
  }
  if(!$('resize').hidden){
    const [x,y,w,h]=rawFrame(), values=[x,y,x+w,y+h];
    values.forEach((v,k)=>{
      const input=$('edge'+k),minimum=Math.min(.06,k%2?h:w);
      input.min=k<2?0:values[k-2]+minimum;input.max=k<2?values[k+2]-minimum:1;input.value=v;
    });
  }
}
function photoControls(){return free()?[['zoom','size'],['x','cx'],['y','cy']]:[['zoom','zoom'],['x','x'],['y','y']];}
for(const id of ['zoom','x','y']) $(id).onchange=()=>change(()=>current()[photoControls().find(pair=>pair[0]===id)[1]]=Number($(id).value));
for(const id of ['bg','ink','border','gap','blur']) $(id).onchange=()=>change(()=>state[id]=$(id).type==='range'?Number($(id).value):$(id).value);
$('swap').onclick=()=>{swapFrom=swapFrom===null?selected:null;render();if(swapFrom!==null)note('Takas için ikinci fotoğrafı seç.');};
function resetFrames(){for(const photo of state.photos){photo.frame=null;photo.layer=0;}}
$('remove').onclick=()=>change(()=>{state.photos.splice(selected,1);resetFrames();});
$('clearBg').onclick=()=>change(()=>state.background=null);
async function decode(blob,id){
  const img=new Image();img.src=URL.createObjectURL(blob);
  try{await img.decode();images.set(id,img);}catch(e){URL.revokeObjectURL(img.src);throw e;}
}
async function addFiles(files,background=false){
  if(!files.length)return;
  document.querySelector('main').inert=true;
  const ids=[];let failed=0;
  try{
    for(const file of [...files].slice(0,background?1:stamp()?48-state.photos.length:Infinity)){
      const id=crypto.randomUUID();
      try{await decode(file,id);blobs.set(id,file);ids.push(id);}catch{failed++;}
    }
    if(ids.length)change(()=>{
      if(background){state.background=ids[0];return;}
      resetFrames();
      for(const id of ids)state.photos.push({id,cx:.5,cy:.5,size:.8,x:.5,y:.5,zoom:1,left:0,right:0,top:0,bottom:0,layer:0});
      selected=state.photos.length-1;
    });
    if(failed)alert(`${failed} fotoğraf açılamadı. JPEG, PNG veya WebP deneyebilirsin.`);
  }finally{document.querySelector('main').inert=false;}
}
for(const id of ['add','start']) $(id).onclick=()=>$('files').click();
for(const id of ['files','backfile']) $(id).onchange=async()=>{await addFiles($(id).files,id==='backfile');$(id).value='';};
const desk=document.querySelector('.desk');
desk.ondragover=e=>e.preventDefault();
desk.ondrop=e=>{e.preventDefault();if(!document.querySelector('main').inert)addFiles(e.dataTransfer.files);};

function point(e){const r=preview.getBoundingClientRect();return [(e.clientX-r.left)/r.width,(e.clientY-r.top)/r.height];}
let gesture=null;
function hitHandle(e){
  const r=preview.getBoundingClientRect();
  const radius=e.pointerType==='touch'?22:12;
  let nearest=-1,best=Infinity;
  handles.forEach(([x,y],k)=>{
    const dx=e.clientX-r.left-x,dy=e.clientY-r.top-y,d=dx*dx+dy*dy;
    if(Math.abs(dx)<=radius+(k%2?6:0) && Math.abs(dy)<=radius+(k%2?0:6) && d<best){nearest=k;best=d;}
  });
  return nearest;
}
new ResizeObserver(()=>{if(!$('editor').hidden)paint();}).observe(preview);
const pointers=new Map();
function distance(){const [a,b]=pointers.values();return Math.hypot(a[0]-b[0],a[1]-b[1]);}
preview.onpointerdown=e=>{
  const pos=point(e);
  if(pointers.size>=2 || gesture?.edge!==undefined)return;
  if(!gesture){
    const edge=hitHandle(e);
    if(edge>=0){
      const [x,y,w,h]=rawFrame();
      gesture={before:structuredClone(state),edge,start:pos[edge%2],origin:[x,y,x+w,y+h][edge],moved:false};
      pointers.set(e.pointerId,pos);preview.setPointerCapture(e.pointerId);paint();return;
    }
    const hit=boxes.findLast(({rect:[x,y,w,h]})=>pos[0]>=x && pos[0]<=x+w && pos[1]>=y && pos[1]<=y+h);
    if(!hit)return;
    if(swapFrom!==null){pick(hit.i);return;}
    pick(hit.i);gesture={before:structuredClone(state),moved:false};
  }
  preview.setPointerCapture(e.pointerId);pointers.set(e.pointerId,pos);
  if(pointers.size===2){gesture.distance=distance();gesture.scale=current()[free()?'size':'zoom'];}
};
preview.onpointermove=e=>{
  const last=pointers.get(e.pointerId);
  if(!last || !gesture){
    const k=hitHandle(e);
    preview.style.cursor=k<0?'default':k%2?'ns-resize':'ew-resize';return;
  }
  const pos=point(e),p=current();pointers.set(e.pointerId,pos);
  if(gesture.edge!==undefined){
    const {edge,origin,start}=gesture,delta=pos[edge%2]-start;
    if(!delta && !gesture.moved)return;
    setEdge(edge,origin+delta);gesture.moved=true;paint();return;
  }
  if(pointers.size===2)p[free()?'size':'zoom']=clamp(gesture.scale*distance()/Math.max(.0001,gesture.distance),free()?.1:1,4);
  else if(free()){p.cx=clamp(p.cx+pos[0]-last[0],0,1);p.cy=clamp(p.cy+pos[1]-last[1],0,1);}
  else{
    const [,W,H]=formats[state.format],img=images.get(p.id),[,,w,h]=boxes.find(b=>b.i===selected).rect;
    const scale=Math.max(W*w/img.width,H*h/img.height)*p.zoom;
    if(img.width*scale-W*w>.01)p.x=clamp(p.x-(pos[0]-last[0])*W/(img.width*scale-W*w),0,1);
    if(img.height*scale-H*h>.01)p.y=clamp(p.y-(pos[1]-last[1])*H/(img.height*scale-H*h),0,1);
  }
  gesture.moved=true;paint();
};
preview.onpointerup=preview.onpointercancel=e=>{
  pointers.delete(e.pointerId);
  if(gesture && !pointers.size){
    const g=gesture;gesture=null;
    if(e.type==='pointercancel'){state=g.before;render();}
    else if(g.moved)record(g.before);
    else paint();
  }
};
async function download(kind){
  const target=document.createElement('canvas');draw(target,state,images);
  const name=`dump-collage-${state.format}`;
  if(kind==='pdf'){
    const {jsPDF}=await import('jspdf');
    const pdf=new jsPDF({orientation:target.width>target.height?'landscape':'portrait',unit:'mm',format:'a4',compress:true});
    pdf.addImage(target,'PNG',0,0,pdf.internal.pageSize.getWidth(),pdf.internal.pageSize.getHeight());
    pdf.save(name+'.pdf');return;
  }
  let blob=await new Promise(resolve=>target.toBlob(resolve,'image/png'));
  if(['portrait','stamp','landscape'].includes(state.format)){
    const {printDensity}=await import('./density.js');blob=await printDensity(blob);
  }
  const link=document.createElement('a');link.href=URL.createObjectURL(blob);link.download=name+'.png';link.click();
  setTimeout(()=>URL.revokeObjectURL(link.href),60000);
}
for(const kind of ['pdf','png']) $(kind).onclick=()=>download(kind).catch(()=>note('Dosya oluşturulamadı. Tekrar dene.'));
async function restore(){
  document.querySelector('main').inert=true;
  try{
    const draft=await load('draft');
    if(draft){
      for(const id of new Set([...draft.photos.map(p=>p.id),draft.background].filter(Boolean)))await decode(await load(id),id);
      state=draft;$('resume').hidden=false;note('Son taslağın bu cihazda kayıtlı.');
    }
  }catch{note('Yerel taslak açılamadı.');}
  finally{render();document.querySelector('main').inert=false;}
}
restore();
