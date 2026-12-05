# Native workshop calendar windows

This slice extends the existing country calendar with workshop start windows and
selected national holiday closures. It uses the existing Living Time clock,
country ownership, workshop machinery, stock custody, worker selection and paid
settlement. It adds no independent production timer, inventory or currency owner.

## Player and owner controls

The original calendar settings phone now contains a separate workshop shift row
for each country. Authorized owners can set local opening days and hours using
the existing bounded form and revision check. Country time offsets apply in the
same way as shop, restaurant and academy hours. National notices can select
`workshops` among the services that close on that date.

An absent workshop window stays open, preserving existing behavior. Calendar
closures apply only with a healthy active Living Time clock. Merely viewing or
editing a window does not advance the clock or grant items, payments or work.
The phone retains the original five-line row limit; the workshop service has its
own row rather than increasing that limit.

## Prospective admission and existing custody

The actual registered workshop country controls new manufacturing admission and
new fuel transfers. When its local window is closed, a fresh candidate cannot
reserve stock, start furnishing, initiate refueling or select a new machining
operation. Original profession, authority, public-deed and physical checks still
apply when the window opens.

Once the original owner has accepted a job or custody transfer, closing time does
not cancel or freeze it. The existing reservation validation, physical fuel
transfer, machine work, output capture, stock transfer and paid settlement remain
responsible for completion. A previously recorded incomplete furnishing receipt
may pass only through the original recovery routine, including its same-bay,
physical marker, deed, isolation and save checks; recovery cannot fall through to
a fresh manufacturing start while the window is closed.

## Persistence and compatibility

The service is appended after the three existing enum values, retaining their
wire ordinals and holiday bits. Calendar preferences containing only the original
services continue to serialize in canonical schema 1. Explicit workshop hours or
the workshop holiday bit require schema 2. Removing the final workshop setting
returns the payload to its canonical schema 1 representation.

The existing strict loader compares the decoded data with canonical encoding.
It rejects mislabeled versions, unsupported versions, invalid types or bounds,
unknown fields and noncanonical payloads without silently rewriting them. An
unreadable original remains preserved and inactive.

## Verification and scope

Focused checks cover original-service compatibility, explicit schema 2 use,
quarantine of invalid or unknown versions, exact holiday bits, country offsets,
overnight windows, clock-disabled behavior and the bounded owner form.

The native fixture
`actualWorkshopHoursDeferNewWorkButPreserveAcceptedNativeCustodyThroughClosing`
uses the existing paid-stock and autonomous native workshop fixture. It waits
through genuine closed-window scheduler ticks, opens a shift until the original
job reservation is observed, then closes it while the same machinery and custody
finish. It retains the original checks for exact stock, finite inputs, payments,
native machine work, captured output and durable receipts. The calendar setting
is also read through the actual phone packet and saved native file, with the
original IO completion barrier before reopening the file.

The new native fixture passed in the frozen combined full-pack run: 68 native
cases and 592 JVM cases in 82 suites, with no failures or skips. Its actual
original reservation was followed by successful native machining and settlement
while new starts remained closed. The original native file and phone packet also
passed. [The exact evidence](RUNTIME_VERIFICATION_9D4F5A3.md) separates this local
source result from fresh committed-source hosted qualification. This does not complete the expansion's
other seasonal, travel, hospital, seclusion or offline simulation work.
