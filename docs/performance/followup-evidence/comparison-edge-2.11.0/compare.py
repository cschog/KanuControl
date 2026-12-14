import json,pathlib,statistics,collections
p=pathlib.Path(__file__).resolve().parent
def med(x):
 x=[v for v in x if v is not None]
 return round(statistics.median(x),3) if x else None
out={}
for env in ['test','prod']:
 r=json.loads((p/(env+'-runs.json')).read_text())[0];o={'createdAt':r['createdAt'],'runId':r['id'],'cases':{},'requests':{}}
 for case in dict.fromkeys(s['scenario'] for s in r['samples']):
  ss=[s for s in r['samples'] if s['scenario']==case]
  o['cases'][case]={k:med([s[k] for s in ss]) for k in ['actionMs','httpMs','reloadMs','responseJsonBytes']}
  for k in ['backendMs','databaseMs']:o['cases'][case][k]=med([s['backend'][k] for s in ss if s['backend']])
  for kind in dict.fromkeys(h['kind'] for s in ss for h in s['httpMeasurements']):
   hs=[h for s in ss for h in s['httpMeasurements'] if h['kind']==kind]
   a={k:med([h[k] for h in hs if h[k] is not None]) for k in ['totalMs','tokenMs','ttfbMs']}
   for name in ['server-total','jwt-decode','tenant-initialize','audit-register','mvc','connection-acquire','jdbc-execute','jdbc-commit']:
    a[name]=med([h['serverTimings'][name][1] for h in hs if name in (h['serverTimings'] or {})])
   a['outside']=med([h['totalMs']-h['tokenMs']-h['serverTimings']['server-total'][1] for h in hs if 'server-total' in (h['serverTimings'] or {})])
   a['statuses']=dict(collections.Counter(str(h['status']) for h in hs));a['protocols']=list(set(h['protocol'] for h in hs));a['cloudflare']=sum(h['viaCloudflare'] is True for h in hs);a['maxAttempts']=max(h['attempts'] for h in hs)
   o['requests'][case+'/'+kind]=a
 out[env]=o
(p/'summary.json').write_text(json.dumps(out,indent=2))
for env,o in out.items():
 print(env,o['createdAt'])
 for k,v in o['cases'].items():print(k,v)
 for k,v in o['requests'].items():print(k,' '.join(f'{a}={v[a]}' for a in ['totalMs','server-total','outside','audit-register','mvc','jdbc-execute','jdbc-commit','statuses']))
