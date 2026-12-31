const V='wallet-2',F=['./','index.html','manifest.webmanifest','icon-192.png','icon-512.png','stone.jpg','poppins-latin-400-normal.woff2','poppins-latin-600-normal.woff2','poppins-latin-700-normal.woff2'];
self.addEventListener('install',e=>e.waitUntil(caches.open(V).then(c=>c.addAll(F)).then(()=>self.skipWaiting())));
self.addEventListener('activate',e=>e.waitUntil(caches.keys().then(k=>Promise.all(k.filter(x=>x.startsWith('wallet-')&&x!==V).map(x=>caches.delete(x)))).then(()=>self.clients.claim())));
// newest version when online, saved copy when offline
self.addEventListener('fetch',e=>{const u=new URL(e.request.url);if(e.request.method!=='GET'||u.origin!==location.origin)return;
 e.respondWith(fetch(e.request).then(r=>{if(r.ok){const c=r.clone();caches.open(V).then(x=>x.put(e.request,c))}return r}).catch(()=>caches.match(e.request,{ignoreSearch:true})))});
