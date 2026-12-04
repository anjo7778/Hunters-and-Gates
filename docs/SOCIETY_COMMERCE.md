# Society commerce, professional services and guild organizations

Phase 3 extends the pinned Hunter Society owners instead of running a second
economy or replacing existing guilds. The implementation is in
`addon/src/main/java/com/huntersandgates/society/commerce/`; its data is an inline
section of the existing `HunterSocietySavedData` save through `SocietyServices`.
The native guild registry remains `GuildSavedData`.

## Authoritative resources

| Resource | Authority | Extension behavior |
| --- | --- | --- |
| Player gold | Native `PlayerGuildFunds` and SLR player capability | Debit real funds when bidding or reserving labor; credit real proceeds on collection |
| NPC spending money | `SocietyHunterProfile.marketGold` | Real funded bids, earned professional fees, sponsorship reserves and refunds |
| Guild money | `GuildTreasuryManager` | Uses its existing NPC treasury/player guild account routing for offices and business sponsorships |
| Auction property | One exact serialized `ItemStack` in the commerce lot | Removes the actual submitted stack, transfers one owner, returns the exact stack once |
| Loaded NPC equipment | A temporary view of that NPC's owned lot | Native combat uses the real item; wear and changing components are captured back into its lot |
| Crafting inputs | Actual submitted stacks held by one commission | Consumed after completed work, or returned when canceled; prospective outputs are never claimable while work is pending |
| Salaries, ordinary market stock and XP | Existing native managers | No additional daily salary, combat XP, artificial rare item stock or replacement progression system |

Escrow is a transaction liability, not an alternative personal wallet. Pending
outbid refunds and sale proceeds remain payable if the native recipient is
offline or cannot receive money. A payment is removed only after its native
credit succeeds. Insurance is the one deliberately pooled reserve: only actual
premiums can fund claims.

## Auctions and actual NPC ownership

The market page can offer the item currently held by the player, take a funded
bid, cancel an auction without funded bidders, collect an unsold lot, and collect
settled proceeds. The server rechecks ownership, duration, amount, available
money and warehouse capacity for every operation. Auction durations are one to
seven native society days. A player can have at most eight open auctions.

NPCs evaluate ordinary usable equipment against their native role, spending
money and the native market valuation. An NPC's bid ceiling is bounded by its
real available funds; the transaction immediately debits that wallet. Outbid
escrow refunds once. Winning transfers the original item's complete component
data, including damage, custom data, enchantments and custom name.

Usable purchased weapons become the existing native hunter's main weapon. The
native equipment draw path reconstructs the owned stack only when the hunter
draws an item from storage. It does not continually copy the saved original over
the currently held item. Capturing the mutable held stack before sheathing and
native presence removal preserves damage, charges and other component changes.
Breaking or consuming a drawn item tombstones the lot instead of recreating a
fresh copy on the following tick. Native unsafe/render-blocked weapon filters
still apply.

An unused NPC lot may be relisted after seven native days of actual ownership
or since its last failed auction, whichever is later. Private broker trades
can call `purchasePrivateLot` only for an actual non-equipped stored lot of
an active seller and a funded native buyer. Death captures the item's final
condition and removes the verified physical view before the ordinary drop
path. Unresolved equipped property remains locked. A sole existing registered
adult child may inherit a stored, appraisable nonunique first-party equipment
lot if both recorded parents are confirmed dead and no known partner claim
or unresolved physical presence exists. Ambiguous or unregistered estates
remain stored. No gold, XP, power, rank or unique relic inheritance is implied.
The inherited exact item may be selected or sold using ordinary ownership
rules. This limited estate rule requires native validation.

## Specialists and commissions

Professions come from the persistent life record, with the existing native
staff role as a fallback. The provider must be alive, available for ordinary
work, uninjured and in the appropriate profession. The worker can have at most
three active commissions. Work progresses once per committed native day and
records actual professional work through `LifeState.recordProfessionalWork`.
A completed order increases earned native professional reputation by one; it
does not grant combat XP.

| Service | Actual requirements | Result |
| --- | --- | --- |
| Blacksmith/engineer repair | Damaged held equipment, its valid native repair material in the other hand, real labor fee | Changes damage only; preserves the original stack's other components |
| Ordinary crafting commission | A supported registered `CraftingRecipe`, every real ingredient, an appropriate profession and a labor fee | Calls the actual recipe's match/assemble/remainder methods and returns its actual output |
| Enchanter commission | Held equipment, a real enchanted book and paid labor | Applies compatible native book enchantments within each enchantment's native maximum; preserves equipment wear and other components |
| Alchemist commission | One native brewing input, a valid reagent, an additional blaze powder and paid labor | Uses the server's registered `PotionBrewing` conversion and preserves ingredient container remainders |

Higher native rarity or enchantment levels require earned professional
reputation. Work duration and fees are finite and calculated before submission.
An enchanter cannot invent an enchantment without its real book; an alchemist
cannot create a potion without its registered material conversion. Equipment
engineers and researchers can perform appropriate ordinary registered recipes,
including mod recipes that meet that interface. Specialized workstation recipe
types and special crafting recipes remain with their native workstations.

Quotes and submission share the same preparation logic. The portal presents
the actual fee and work duration before accepting payment and checks that the
reviewed materials have not changed. All submitted material stacks are held
until the work completes. Manual cancellation pays only completed labor and
returns the original unconsumed materials. A deceased or retired worker cannot
finish a prospective product: the original materials and unearned fee become
returnable. Claims require enough inventory space and cannot be replayed.
Changing to another profession pauses unfinished work that requires the
original profession.

## Paid personal and organizational services

**Managers.** Association workers, researchers and civilian managers can accept
one player's paid retainer. On an actual work day they collect that player's
payable proceeds or report newly ready commissions while the customer is
available in a loaded server level. Idle and offline days do not earn fees.
Unused retainer is refundable at cancellation or expiry. Management does not
create income or complete commissions on the customer's behalf.

**Workshop sponsorship.** An available specialist can reserve a small share of
its actual native wallet for a player with an already recorded gate clear and
the required public reputation. A later native solo or party clear earns the
finite campaign reserve. Expiry without that outcome returns the money to the
same sponsor. A persisted cooldown prevents repeatedly charging a sponsor for
the same campaign window.

**Guild business sponsorship.** Eligible native economic/competitive guilds
offer commercial sponsorship through their existing organization treasury.
They commit at most one percent of treasury, capped at 5,000 gold, to a campaign
lasting fourteen native days. A recorded subsequent clear pays the actual
escrow once; an unsuccessful campaign returns that exact reserve through
`GuildTreasuryManager`. No second corporate balance or duplicate guild owner is
created. Player-owned guilds are not enrolled as autonomous business sponsors.

**Private security.** Hiring requires an actual loaded, nearby, independent,
noncanonical hunter. The server verifies proximity and native hostility; a
client-supplied UUID cannot summon a distant guard. The retainer reserves the
same native hunter against other ordinary/public contracts. Through loaded
terrain the guard follows its actual customer and can target an actual hostile
monster attacking that customer. Existing native combat performs attacks and
pays its usual combat costs. There is no teleportation, chunk request or gate
crossing. Pay requires observed local duty; unused days refund. A temporary
relationship is acknowledged by the native ally resolver for the paid contract
and ends with it. The player's native ally-selection UI mode and preexisting
alliances are preserved.

**Insurance.** A premium of 50 gold per covered native day funds the shared
insurer reserve. A genuine server death event can trigger one claim, capped by
both the policy limit and available reserve. Clients cannot assert a death or
request a fabricated loss. The premium is nonrefundable; a claim cannot mint
missing funds or pay twice after a reload.

## Native guild coverage and the organization extension

The pinned native implementation already supplies recruitment search and
negotiated contracts, treasury/payroll, member retention and internal grade
promotions, raid teams, gate rights and preparation, equipment markets, guild
acquisition/mergers and financial decline/disbanding. These remain owned by
`HunterRecruitmentContractManager`, `GuildTreasuryManager`, `GuildCareerManager`,
`NpcGuildBootstrap`, `GuildAcquisitionManager` and the native simulation/lifecycle
rules. The extension does not call those daily systems a second time.

The missing recurring leadership identity is supplied by a bounded organization
record. Native NPC guild `ownerUUID` is a synthetic organization identity; it is
not treated as the UUID of a living hunter. The extension remembers an actual
roster member as leader and projects that person into the existing native
`ownerName` and `GUILD_MASTER` grade. It preserves the guild's original ID,
treasury, teams and owner UUID. An existing valid canonical leader is preserved.
Native player ownership immediately disables NPC leadership elections.

If a leader dies, retires or leaves the native roster, one eligible living member
can succeed them. The same day cannot repeat the succession. For noncanonical
NPC leadership, an experienced ambitious officer with sufficiently low loyalty
can propose a two-day challenge after a fourteen-day leadership/cooldown
interval. Existing members' native loyalty, ambition, reliability, discipline,
reputation and recorded wins determine support. A majority changes the actual
native master/vice-master grades and leader name. Failed challenges have a
bounded career-satisfaction consequence. Neither outcome creates combat stats
or an additional guild owner.

### Regional recruitment offices

A native player guild owner may open a regional office outside its registered
home region. Mature, well-funded native economic/competitive guilds may also
choose to expand on a bounded schedule. Each guild has at most three offices.
Opening costs 500 native treasury gold; each operating day costs 25. Offices are
Phase 3 organization/service records, not physical buildings or generated city
chunks.

These offices do actual work: they search a bounded cursor of registered local
free agents and create ordinary native recruitment offers with a real signing
bonus and native expected salary. Native interest scoring, competition with
other guild offers, acceptance, signing payment, membership and salary assignment
remain in `HunterRecruitmentContractManager`. The office never hires by editing
membership itself. It waits for the actual native decision and does not submit
the same offer repeatedly.

Both regions must allow ordinary travel. The native decision path rechecks
current regional policy and office funding, so an offer made before a border
closure cannot bypass the closure. Insufficient treasury or closed borders
suspend the office and withdraw its unaccepted offers. The owner can close an
office without undoing already completed native recruitment contracts. Merged
or disbanded guilds cannot be recreated by stale office records.

## Persistence and bounded work

`CommerceState` and its nested `OrganizationsState` are serialized inside the
native society save. The same save therefore contains NPC wallet changes,
guild economic-account changes, original item escrow, contract reserves,
native recruitment offers and replay checkpoints. The native guild registry is
still a separate native `SavedData`; leadership projections are reconciled from
the stored stable leader identity, rather than claiming cross-file filesystem
atomicity that the native owners do not provide.

All work runs on the owning server thread. The scheduler uses the native
committed society cycle, persisted work cursors, a supplied operation budget
capped at 32 and a short per-call time budget. It performs no wall-clock catch-up
and requests no chunks. Each queue is bounded: 512 item lots, 256 commissions,
1,024 payable transactions, 512 service contracts, 16,384 queued hunter IDs,
512 organization records, three offices per guild and 256 extension-owned
native recruitment offers. Completed/claimed records and old closed owned
offers are pruned only when they no longer hold resources or active contracts.

Malformed data, duplicate identities, invalid escrow and unknown schemas are
rejected for the enclosing carrier to quarantine. They do not silently reset
balances, manufacture resources or erase an unknown future save. A recipient
or registry that cannot be resolved leaves its exact property/payment pending.

## Regression evidence

`CommerceRulesTest` covers integer overflow limits, funded NPC bid ceilings and
finite work pricing. `NativeSocietyCommerceGameTests` exercises real native
wallets, exact item components, outbids/refunds, actual save/load, native draw and
sheath, changing wear/charges, item consumption, actual hunter death and duplicate
drop exclusion, paid repair/crafting/enchanting/brewing, worker death, actual
management work, loaded guard behavior, real player death insurance and corrupt
save rejection.

`NativeSocietyGuildGameTests` exercises stable native leadership, valid canonical
and player owner preservation, native death succession, timed roster voting,
actual guild and society serialization, native treasury-funded offices,
production recruitment acceptance and signing payments, current-policy vetoes,
unfunded office suspension, and business sponsorship paid by actual native
gate-clear records or refunded at expiry. The full pack verification result is
recorded with the parent Phase 3 integration evidence; this document describes
the assertions rather than substituting a test count for a completed run.
