// PNG pHYs stores pixels per metre; 300 pixels per inch rounds to 11811.
export async function printDensity(blob){
  const bytes=new Uint8Array(await blob.arrayBuffer()), view=new DataView(bytes.buffer);
  const chunk=new Uint8Array(21), data=new DataView(chunk.buffer);
  data.setUint32(0,9);chunk.set([112,72,89,115],4);
  data.setUint32(8,11811);data.setUint32(12,11811);chunk[16]=1;
  let crc=0xffffffff;
  for(const byte of chunk.subarray(4,17)){
    crc^=byte;
    for(let bit=0;bit<8;bit++)crc=(crc>>>1)^((crc&1)?0xedb88320:0);
  }
  data.setUint32(17,crc^0xffffffff);
  const parts=[bytes.subarray(0,33),chunk];
  for(let offset=33;offset<bytes.length;){
    const next=offset+view.getUint32(offset)+12;
    if(view.getUint32(offset+4)!==0x70485973)parts.push(bytes.subarray(offset,next));
    offset=next;
  }
  return new Blob(parts,{type:'image/png'});
}
