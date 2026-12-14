import json,pathlib,statistics,collections
p=pathlib.Path(__file__).resolve().parent
logs=[json.loads(line) for line in (p/'nginx.jsonl').read_text().splitlines()]
index=collections.defaultdict(list)
for log in logs:index[log['id']].append(log)
def median(a):return round(statistics.median(a),3) if a else None
out={}
for env in ['test','prod']:
 r=json.loads((p/(env+'-runs.json')).read_text())[0];groups=collections.defaultdict(list);missing=[]
 for s in r['samples']:
  for h in s['httpMeasurements']:
   matches=[l for l in index[h['requestId']] if l['host']==('test.kanucontrol.de' if env=='test' else 'kc.kanucontrol.de')]
   if len(matches)!=1:missing.append(h['requestId']);continue
   l=matches[0];row={'browserMs':h['totalMs'],'status':h['status']}
   for key in ['request_seconds','upstream_connect_seconds','upstream_header_seconds','upstream_response_seconds']:
    try:row[key]=float(l[key])*1000
    except ValueError:row[key]=None
   row['outsideEdgeMs']=row['browserMs']-row['request_seconds'] if row['request_seconds'] is not None else None
   server=(h.get('serverTimings') or {}).get('server-total')
   row['serverMs']=server[1] if server else None
   row['upstreamOutsideServerMs']=row['upstream_response_seconds']-row['serverMs'] if row['serverMs'] is not None and row['upstream_response_seconds'] is not None else None
   row['edgeMinusUpstreamMs']=row['request_seconds']-row['upstream_response_seconds'] if row['request_seconds'] is not None and row['upstream_response_seconds'] is not None else None
   groups[s['scenario']+'/'+h['kind']].append(row)
 out[env]={'missingOrDuplicate':missing,'matched':sum(map(len,groups.values())),'groups':{k:{'count':len(rows),**{field:median([r[field] for r in rows if r[field] is not None]) for field in rows[0] if field!='status'}} for k,rows in groups.items()}}
(p/'edge-summary.json').write_text(json.dumps(out,indent=2)+'\n')
print(json.dumps(out,indent=2))
