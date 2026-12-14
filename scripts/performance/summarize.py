"""Summarize real local benchmark records; no percentiles from tiny samples."""
import collections, json, statistics, sys
from pathlib import Path
rows=[]
for line in Path(sys.argv[1]).read_text().splitlines():
    if line.startswith('KC_PERF_LOCAL '): rows.append(json.loads(line.removeprefix('KC_PERF_LOCAL ')))
if len(rows)!=20: raise SystemExit(f'Expected 20 measured samples, got {len(rows)}')
out={'conditions':'Local PostgreSQL, JVM 21, Spring proxy service update incl commit, synthetic data; 2 warm-ups + 5 samples per case; no HTTP/browser/network measurement','cases':{},'stages':{},'queries':{}}
for case in dict.fromkeys(r['scenario'] for r in rows):
    subset=[r for r in rows if r['scenario']==case]
    result={}
    for key in ['service-with-commit','transaction','jdbc-execute','jdbc-commit','connection-acquire']:
        values=[r['timings'][key][1] for r in subset]
        result[key]={'medianMs':statistics.median(values),'minMs':min(values),'maxMs':max(values),'counts':sorted(set(r['timings'][key][0] for r in subset))}
    out['cases'][case]=result
for key in rows[0]['timings']:
    if key.startswith('sql-'):
        vals=[r['timings'][key] for r in rows if key in r['timings']]
        out['queries'][key]={'executionCount':sum(v[0] for v in vals),'totalMs':sum(v[1] for v in vals),'maxSingleMs':max(v[2] for v in vals)}
    elif key not in out['cases']['unchanged']:
        vals=[r['timings'][key][1] for r in rows if key in r['timings']]
        out['stages'][key]={'medianMs':statistics.median(vals),'maxMs':max(vals)}
# Include hashes only present in changed cases.
for row in rows:
    for key in row['timings']:
        if key.startswith('sql-') and key not in out['queries']:
            vals=[r['timings'][key] for r in rows if key in r['timings']]
            out['queries'][key]={'executionCount':sum(v[0] for v in vals),'totalMs':sum(v[1] for v in vals),'maxSingleMs':max(v[2] for v in vals)}
Path(sys.argv[2]).write_text(json.dumps(out,indent=2))
print(json.dumps(out,indent=2))
