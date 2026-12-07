# Earned Monarch army orders

Dragon and beast Monarchs can inspect their earned reserve and save the formation
for their next native paid deployment:

```text
/huntermonarch army
/huntermonarch army formation auto
/huntermonarch army formation assault
/huntermonarch army formation guard
```

The same roster and instructions appear in `/huntermonarch development`.
These commands require the actual Destruction or Evolution identity, earned and
effective Master mastery, all three original lineage specializations and the
earned Command certificate. The certificate requires twelve useful paid summon
outcomes across four targets and three encounters. A family name, displayed
title or stored formation cannot substitute for those prerequisites.

## Formations and payment

| Choice | Next paid deployment |
| --- | --- |
| Auto | The existing player behavior: crouching selects guard; otherwise select assault. |
| Assault | Include the earned assault reserve regardless of crouching. It trades health for speed and damage. |
| Guard | Include the earned guard reserve regardless of crouching. It remains close to its owner. |

The reserve contains up to five earned members: the three original lineage
members, one assault reserve and one guard reserve. Only three bodies can be
active. A reserve replaces one standard member; it never adds a fourth body.
Before Command is learned, the original automatic formation rules remain in use.

Selecting an order only changes owned metadata. It does not spend or grant
resources, alter cooldowns, create creatures, replace existing bodies or extend
their lives. Actual deployment still requires the original native positive,
unborrowed mana/fatigue payment, collision checks, shared budgets and valid source.
The selected formation takes effect on the next successful paid summon cast.

NPC sovereigns retain their existing autonomous decision: guard at half health
or lower and assault while healthy. An observing player cannot overwrite their
orders through these commands.

## Saved ownership

The player's original attachment system stores schema, owner UUID, Monarch
identity, formation and monotonically increasing revision. The decoder accepts
only the exact schema, fields and types. Foreign owners, mismatched lineages,
unknown schemas, unknown formations, extra fields and malformed revisions are
preserved and refused. Revision exhaustion cannot wrap; repeating the current
valid choice remains idempotent.

Unreadable orders pause the corresponding summon deployment. Destruction's
manifestation also contains a separate transformation: that valid transformation
can still execute and incur its normal payment when its summon step is refused.
Evolution Pack contains only the summon step and can refuse without payment.
This distinction follows the existing mixed-ability transaction rules.

## Shadow ownership and development

Native player Shadow continues to use its original extraction, army and general
controls. The separate NPC Shadow adapter stores its army in the authenticated
Society character profile and controls it autonomously. `/huntermonarch inspect`
shows the nearby authenticated Hunter's actual service, general, doctrine and
recovery state; it does not give the observer command authority.

| Earned NPC Shadow stage | Stored retainers | Active bodies | Actual service required |
| --- | --- | --- | --- |
| Initial retinue | 6 | 3 | Actual eligible hostile defeat provenance. |
| Command | 32 | 4 | Twelve useful retainer outcomes, four targets and three encounters, with an individual general earning four outcomes across three targets and three encounters. |
| Legion | 128 | 6 | Twenty-four useful retainer outcomes, eight targets and six encounters. |

Defeated retainers recover after 600 normal ticks; a serving general recovers
after 300. Recovery makes a stored member eligible for a later paid deployment;
it never resurrects a live body, refunds a cast or extends an expired source.
The active formation and its finite work remain under the original summon lease.

An NPC owner cannot target or damage its own authenticated paid Shadow retainer.
That protection requires the exact live owner, stored runtime binding, original
lease and native payment. Copied tags do not establish ownership. Hostile attacks
remain effective, and source expiry removes the protected binding.

## Verification scope

The new state tests cover round-trip serialization, strict decoding, malformed
and foreign metadata, unchanged orders and revision exhaustion. New native player
fixtures explicitly supply earned prerequisites, then exercise real paid dragon
and beast deployments, live-body stability after order changes, natural source
expiry, original cooldowns and the next paid formation. They do not claim a
natural Command acquisition journey or an actual reconnect/death test.

The corrected long NPC Shadow scenario retains real defeat/service evidence,
original cooldowns, fatigue, range, lifetime and recovery deadlines. Its owner
occupies a physical fenced position with native AI and collision intact; opponents
stand beyond ordinary owner melee reach so that their deaths can be attributed
to actual retainer work. A separate native scenario distinguishes owner attacks,
hostile attacks and copied tags. Source changes alone are not passing test
evidence; current executions are recorded separately from historical runs.
