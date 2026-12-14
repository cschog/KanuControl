"""Read-only aggregation: no IPs, users, query strings or raw log lines in output."""
import collections, json, re
from pathlib import Path
for p in [Path('/etc/nginx/nginx.conf'), Path('/etc/nginx/sites-enabled/kc')]:
    print('CONFIG', p)
    try:
        for line in p.read_text().splitlines():
            if not line.lstrip().startswith('#') and any(x in line for x in ['log_format', 'access_log', 'request_time', 'upstream_response_time']):
                print(line)
    except OSError as e:
        print(type(e).__name__)
counts=collections.Counter(); sizes=collections.Counter(); dates=collections.Counter()
try:
    for line in Path('/var/log/nginx/access.log').open():
        match=re.search(r'\[([^]]+)\] "(GET|PUT|POST|DELETE|PATCH) ([^ ?]+)[^ "]* HTTP/[^\"]+" (\d+) (\d+)', line)
        if not match: continue
        date, method, path, status, size=match.groups()
        if not path.startswith('/api/veranstaltungen'): continue
        path=re.sub(r'/\d+(?=/|$)', '/:id', path)
        key=f'{method} {path} {status}'; counts[key]+=1; sizes[key]+=int(size); dates[date[:11]]+=1
    print(json.dumps({'dates':dict(dates),'routes':[{'route':k,'count':v,'body_bytes_total':sizes[k]} for k,v in counts.items()]}, indent=2))
except OSError as e:
    print(type(e).__name__)
