# Homelab Deployment Notes

## Proxmox Smoke Environment

Current smoke-test target:

- Proxmox host: `192.168.1.74`
- LXC VMID: `107`
- LXC hostname: `eink-sync`
- LXC IP: `192.168.1.97`
- OS: Debian 12 Bookworm
- Resources: 2 cores, 2 GB RAM, 16 GB disk, 512 MB swap
- Network: DHCP on `vmbr0`
- Features: `nesting=1,keyctl=1`
- Unprivileged: yes
- On boot: yes

Installed inside the LXC:

- Docker
- Docker Compose v1
- Git

Project location inside LXC:

- `/opt/eink-sync`

## Smoke Commands

From the Proxmox host:

```bash
pct exec 107 -- bash -lc 'cd /opt/eink-sync && docker-compose up -d backend'
curl http://192.168.1.97:8080/health
```

Expected health response:

```json
{"status":"ok","version":"0.1.0","environment":"development","database":"ok"}
```

## Current Smoke Results

Verified:

- LXC creation succeeded.
- Docker runs inside the unprivileged LXC.
- Backend Docker image builds.
- Backend Docker image measured 146 MB after a no-cache rebuild, under the 150 MB target.
- Backend starts through Docker Compose.
- `/health` returns `database: ok`.
- Real RSS feed add works with xkcd.
- Real sync against xkcd works.
- Latest posts endpoint returns synced posts.
- Sync changes endpoint returns feeds, posts, states.
- Post detail endpoint works.
- Post state update endpoint works.

Known environment note:

- The Proxmox host can reach `http://192.168.1.97:8080`.
- The workstation can ping `192.168.1.97` but TCP to the LXC failed during testing. This appears to be LAN/routing/firewall behavior outside the backend container.

Known product note:

- The current extractor is structurally correct but can pull page boilerplate from pages without clean article markup, such as xkcd. Add a readability-quality pass later.

## Security Note

The smoke `.env` inside `/opt/eink-sync` uses a temporary token. Replace it before treating the LXC as persistent infrastructure.
