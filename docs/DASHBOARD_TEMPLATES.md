# Ready-made dashboards

HomePilot creates a populated **Home** dashboard only when the selected Home Assistant server has no saved dashboards on this device. Existing dashboards—including empty ones—are never replaced or populated automatically.

## Adding a dashboard

Choose **New Dashboard** from dashboard management, or **Choose a template** on an empty dashboard:

- **Home overview:** room summaries, lights grouped by room, and unassigned non-light controls and sensors.
- **Rooms & devices:** expanded controls grouped by room, plus unassigned non-light controls and sensors.
- **Lights:** lights grouped by room, including a **No room** group.
- **Blank:** an empty dashboard for manual editing.

Preview the template with the current home's data, adjust its name and unassigned-device visibility, then add it. Preview controls cannot operate devices. Adding creates and selects a separate dashboard; cancellation does not change saved dashboards. The same template can be added repeatedly under different names.

Names are trimmed, limited to 1–50 characters, and unique without regard to case within one Home Assistant server. This applies to blank creation, templates, and renaming. Different servers may use the same names.

Templates become ordinary editable dashboards. Dynamic blocks discover matching devices, but future app/template revisions never overwrite the saved layout. Offline creation saves the discovery rules; unavailable or stale preview data is labeled and content appears when connected. A missing room or lighting category retains explanatory empty content.

## Unassigned controls and sensors

This section is based on individual Home Assistant entities, not physical hardware groups. It excludes lights, unsupported entities, hidden/disabled entities or devices, and diagnostic/configuration entities. Home Assistant entity and device room assignments are both respected.

Three visibility modes are available during template setup and in the dashboard editor:

- **Show all** (default): show current and future eligible entries.
- **Show none**: hide the section in normal use; restore it through editing.
- **Pick devices**: show only explicitly selected entries; future discoveries start hidden.

Individual visibility switches never send power commands. Changing an entry while in Show all switches to Pick devices, keeping the other currently visible entries selected. Show all and Hide all bulk actions select the corresponding modes. Individual choices require a complete, current home snapshot; mode changes and template creation remain available offline.

Selections use stable entity identities and are retained when an entity is assigned to a room or temporarily disappears. If that identity becomes unassigned again, its explicit selection is restored. An identity change that cannot be matched is treated as a newly discovered entity.

## Storage compatibility

Only current connection-scoped dashboard schema **20** is supported. Previous
development schemas and legacy fields are rejected without rewriting the file;
there is no automatic migration. See [current-format policy](CURRENT_FORMAT_POLICY.md)
for reset guidance. Existing current empty/custom dashboards remain untouched.

Dashboard storage initialization must complete before any mutation. Room, device, and entity registries are published to the dashboard as a complete batch; live state values remain independently updated. Incomplete or failed discovery must not be treated as proof that devices have no room.

## Verification scenarios

- Fresh server: populated Home; existing empty/custom dashboard: unchanged.
- Add, cancel, retry failed Add, duplicate names, repeated copies, and server changes during setup.
- Offline creation, incomplete first discovery, registry refresh/failure, and reconnect.
- Show all discovers new entries; Pick does not; Show none remains editable.
- Individual and bulk visibility changes; room reassignment and identity-preserving return.
- Normal sensors included; hidden/disabled/diagnostic/configuration entries excluded.
- Preview card, bulk, room-detail, retry, and collapse interactions cause no device commands or persisted changes.

Follow the repository agent guide for authorized tests and the final validation gate.
