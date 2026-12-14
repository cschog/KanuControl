#!/usr/bin/env python3
"""Bounded anonymous HTTPS comparison; never sends tokens or changes events."""
import argparse, collections, datetime, json, pathlib, statistics, subprocess, tempfile, uuid

TARGETS = {'test': 'test.kanucontrol.de', 'prod': 'kc.kanucontrol.de'}

def sample(environment, direct, edge):
    host = TARGETS[environment]
    with tempfile.TemporaryDirectory(prefix='kc-origin-') as tmp:
        headers = pathlib.Path(tmp) / 'headers'
        command = ['curl', '--silent', '--show-error', '--noproxy', '*', '--http2',
                   '--connect-timeout', '5', '--max-time', '15', '--output', '/dev/null',
                   '--dump-header', str(headers), '--write-out', '%{json}',
                   '--header', 'Cache-Control: no-cache', '--header', 'X-KC-Measure: ' + str(uuid.uuid4())]
        if direct:
            command += ['--resolve', f'{host}:443:{edge}']
        else:
            # Split DNS maps IPv4 to LAN; IPv6 is the observed public Cloudflare route.
            command += ['--ipv6']
        command += [f'https://{host}/api/admin/performance/probe']
        result = subprocess.run(command, capture_output=True, text=True)
        row = {'environment': environment, 'path': 'origin' if direct else 'public-ipv6'}
        try:
            data = json.loads(result.stdout)
        except json.JSONDecodeError:
            data = {}
        row.update({key: data.get(key) for key in ['response_code', 'remote_ip', 'http_version',
                    'time_namelookup', 'time_connect', 'time_appconnect', 'time_starttransfer', 'time_total', 'ssl_verify_result']})
        row['curlExit'] = result.returncode
        row['error'] = result.stderr.strip() or None
        text = headers.read_text() if headers.exists() else ''
        parsed = dict((line.split(':', 1)[0].lower(), line.split(':', 1)[1].strip()) for line in text.splitlines() if ':' in line)
        row['cloudflare'] = 'cf-ray' in parsed
        row['valid'] = result.returncode == 0 and data.get('response_code') == 401
        if not direct and not row['cloudflare']:
            row['valid'] = False
            row['error'] = row['error'] or 'Public route did not return a Cloudflare header.'
        return row

def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--edge-ip', default='192.168.100.34', help='Trusted LAN IP of edge-prod')
    parser.add_argument('--output', type=pathlib.Path, default=pathlib.Path('kc-origin-comparison.json'))
    args = parser.parse_args()
    import ipaddress
    ipaddress.ip_address(args.edge_ip)
    rows = []
    # One discarded warm-up per route. Fresh curl processes use fresh connections in all cases.
    for env in TARGETS:
        for direct in [False, True]:
            warmup = sample(env, direct, args.edge_ip)
            if not warmup['valid']:
                rows.append(dict(warmup, warmup=True))
    for iteration in range(1, 8):
        routes = [(env, direct) for env in TARGETS for direct in [False, True]]
        if iteration % 2 == 0:
            routes.reverse()
        for env, direct in routes:
            rows.append(dict(sample(env, direct, args.edge_ip), iteration=iteration))
    summary = {}
    for env in TARGETS:
        for path in ['public-ipv6', 'origin']:
            selected = [r for r in rows if r['environment'] == env and r['path'] == path and not r.get('warmup')]
            valid = [r for r in selected if r['valid']]
            summary[env + '/' + path] = {'valid': len(valid), 'failed': len(selected) - len(valid),
                'medianMs': {k: round(statistics.median(r[k] for r in valid) * 1000, 3) if valid else None
                             for k in ['time_namelookup', 'time_connect', 'time_appconnect', 'time_starttransfer', 'time_total']},
                'remoteIPs': sorted(set(r['remote_ip'] for r in valid)),
                'cloudflare': dict(collections.Counter(str(r['cloudflare']) for r in valid))}
    report = {'createdAt': datetime.datetime.now(datetime.timezone.utc).isoformat(),
              'conditions': 'Anonymous expected 401; no credentials; TLS verified; curl HTTP/2 negotiation; fresh connection each sample; one warm-up and seven alternating samples per route. Not equivalent to browser HTTP/3 reused connections or authenticated saves.',
              'samples': rows, 'summary': summary}
    args.output.write_text(json.dumps(report, indent=2) + '\n')
    print(json.dumps(summary, indent=2))
    return 0 if all(r['valid'] for r in rows) else 1

if __name__ == '__main__':
    raise SystemExit(main())
