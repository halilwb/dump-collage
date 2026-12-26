const database=new Promise((resolve,reject)=>{
  const open=indexedDB.open('dump-collage-web',1);
  open.onupgradeneeded=()=>open.result.createObjectStore('studio');
  open.onsuccess=()=>resolve(open.result);
  open.onerror=()=>reject(open.error);
});
export async function load(key){
  const db=await database;
  return new Promise((resolve,reject)=>{
    const request=db.transaction('studio').objectStore('studio').get(key);
    request.onsuccess=()=>resolve(request.result);
    request.onerror=()=>reject(request.error);
  });
}
export async function save(state,assets){
  const db=await database;
  return new Promise((resolve,reject)=>{
    const tx=db.transaction('studio','readwrite'), store=tx.objectStore('studio');
    for(const [id,blob] of assets) store.put(blob,id);
    store.put(state,'draft');
    tx.oncomplete=resolve;tx.onabort=()=>reject(tx.error);
  });
}
