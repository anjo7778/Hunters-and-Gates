// Reproducible native assets and notices from the same source pin as the Java port.
import {mkdirSync, readFileSync, writeFileSync} from 'node:fs';
import {dirname, join} from 'node:path';
import {execFileSync} from 'node:child_process';
import {createHash} from 'node:crypto';

const commit = '8fabccd3e2753907cbb102a8c0d6e84aa150f65c';
const digest = bytes => createHash('sha256').update(bytes).digest('hex');
export function prepareStaffResources(upstream, output) {
    const root = join(output, 'src/main/resources');
    const prefix = 'src/main/resources/';
    const paths = execFileSync('git', ['-C', upstream, 'ls-tree', '-r', '--name-only', commit, prefix], {encoding: 'utf8'}).trim().split('\n');
    const copied = [], repaired = [];
    const write = (name, bytes) => { const target = join(root, name); mkdirSync(dirname(target), {recursive: true}); writeFileSync(target, bytes); };
    for (const path of paths) {
        const name = path.slice(prefix.length);
        // Art and audio remain byte-for-byte upstream, except the validated
        // redundant frame repair below. Excluded spell constructors and the
        // unregistered auxiliary staff item must not leave loadable orphans.
        if (name.startsWith('assets/wukong/animmodels/animations/biped/fashu/')
                || name === 'assets/wukong/item_skins/staff.json') continue;
        if (!(name.startsWith('assets/wukong/') || name.startsWith('data/wukong/skill_parameters/')
                || name === 'data/wukong/capabilities/weapons/jingubang.json' || name === 'cover.png')) continue;
        const bytes = execFileSync('git', ['-C', upstream, 'show', `${commit}:${path}`], {maxBuffer: 16 * 1024 * 1024});
        if (name === 'assets/wukong/animmodels/animations/biped/dodge/dodge_b1.json') {
            const document=JSON.parse(bytes.toString('utf8'));
            const rootTrack=document.animation[0];
            if (rootTrack.name!=='Root' || rootTrack.time.length!==31 || rootTrack.transform.length!==32
                    || JSON.stringify(rootTrack.transform[30])!==JSON.stringify(rootTrack.transform[31]))
                throw Error('Unexpected upstream backward-dodge redundant frame');
            // Both upstream and target loaders require one transform per time.
            // The extra identical pose has no timestamp; preserve every original
            // timestamp and its indexed pose by removing only that orphan copy.
            rootTrack.transform.pop();
            const corrected=Buffer.from(JSON.stringify(document,null,2)+'\n');
            write(name,corrected);
            repaired.push({path:name,upstreamSha256:digest(bytes),sha256:digest(corrected),
                bytes:corrected.length,reason:'Removed one identical trailing Root transform without a timestamp; all 31 timestamped poses unchanged'});
        } else {
            write(name, bytes);
            copied.push({path: name, sha256: digest(bytes), bytes: bytes.length});
        }
    }
    const license = execFileSync('git', ['-C', upstream, 'show', `${commit}:LICENSE`]);
    write('LICENSE-WUKONG-LGPL-2.1.txt', license);
    write('NOTICE-WUKONG-PORT.txt', `Wukong Compact staff-only NeoForge source port\n\nOriginal source: https://github.com/genkiproject/WukongCompact\nExact source commit: ${commit}\nOriginal creators: P1nero, MoGlasses and the Wukong Compact contributors.\nOriginal project license: GNU Lesser General Public License, version 2.1 (included).\n\nThis modified version adapts the original staff code to Minecraft 1.21.1,\nNeoForge 21.1.259 and Epic Fight 21.17.3.1. Independent spells, clones,\ntransformations and armor registrations are excluded. Native animation and\nart assets retain their original content, with one documented repair: a\nduplicate Root pose without a timestamp in dodge_b1.json is removed. All\ntimestamped poses and timings remain unchanged. The resource manifest records\nbefore/after hashes for that repair and byte-preservation hashes for all others.\nThe corresponding modified source is supplied by the sibling sources JAR and\nreproducible generators in https://github.com/anjo7778/Hunters-and-Gates.\nNo original creator endorsement of this port is asserted.\n`);
    writeFileSync(join(root,'NOTICE-WUKONG-PORT.txt'), `
Reproduction (Java 21, Node.js 20+ and Git):
Extract the corresponding sources JAR and enter its rebuild/ directory. The
included build scripts, generators, wrapper and the provider dependency lock
are the actual inputs used for this port. Obtain the two files whose projectID
values are 405076 (Epic Fight) and 388172 (GeckoLib) from the URLs in
wukong-port-compile/dependencies.lock.json and place them in addon/.runtime-libs/.
The build verifies their sizes and SHA-256. This fixed component lock does not
depend on the enclosing modpack's release version or addon hash.

git clone https://github.com/genkiproject/WukongCompact.git upstream
git -C upstream checkout --detach ${commit}
node tools/prepare_wukong_staff_neoforge.mjs upstream .wukong-port-work
chmod +x addon/gradlew
addon/gradlew -p wukong-port-compile --no-daemon assemble

The repository project and additional acceptance tests are maintained at:
https://github.com/anjo7778/Hunters-and-Gates/tree/integration/sans-playable-completion/wukong-port-compile
The supplied source and scripts are sufficient to reproduce the provider
without relying on a later version of that branch.
`, {flag:'a'});
    write('pack.mcmeta', JSON.stringify({pack: {description: 'Original Wukong staff assets for the native NeoForge port', pack_format: 34}}, null, 2) + '\n');
    write('wukong.mixins.json', JSON.stringify({required: true, minVersion: '0.8', compatibilityLevel: 'JAVA_21',
        package: 'com.p1nero.wukong.mixin', client: ['ItemRendererMixin', 'LocalPlayerAccessor', 'CameraAccessor'],
        mixins: ['BasicAttackMixin', 'EntityStateMixin', 'TechnicianSkillMixin'], injectors: {defaultRequire: 1}}, null, 2) + '\n');
    const guard=JSON.parse(readFileSync(join(output, 'staff-port-required-resources/wukong.staff_input_guard.mixins.json'),'utf8'));
    if (JSON.stringify(guard.client)!==JSON.stringify(['ItemRendererMixin'])) throw Error('Unexpected original required client mixins');
    delete guard.client; // Registered exactly once by the main runtime config.
    write('wukong.staff_input_guard.mixins.json',JSON.stringify(guard,null,2)+'\n');
    write('META-INF/neoforge.mods.toml', `modLoader="javafml"
loaderVersion="[4,)"
license="LGPL-2.1-only"

[[mods]]
modId="wukong"
version="1.0.0-neoforge-staff-port.1"
displayName="Wukong Compact Native Staff Port"
authors="P1nero, MoGlasses, Wukong Compact contributors; NeoForge staff port contributors"
displayURL="https://github.com/genkiproject/WukongCompact"
description='''Original native staff moveset port. Independent Wukong spells are not registered.'''

[[mixins]]
config="wukong.mixins.json"
[[mixins]]
config="wukong.staff_input_guard.mixins.json"

[[dependencies.wukong]]
modId="neoforge"
type="required"
versionRange="[21.1.259]"
ordering="NONE"
side="BOTH"
[[dependencies.wukong]]
modId="minecraft"
type="required"
versionRange="[1.21.1]"
ordering="NONE"
side="BOTH"
[[dependencies.wukong]]
modId="epicfight"
type="required"
versionRange="[21.17.3.1]"
ordering="AFTER"
side="BOTH"
[[dependencies.wukong]]
modId="geckolib"
type="required"
versionRange="[4.9.5]"
ordering="AFTER"
side="BOTH"
`);
    const manifest = {upstream: commit, license: 'LGPL-2.1', licenseSha256: digest(license), bytePreserved: copied, repairs: repaired};
    write('WUKONG-ASSET-PROVENANCE.json', JSON.stringify(manifest, null, 2) + '\n');
    return {upstream: commit, assets: copied.length+repaired.length, repairedAssets:repaired.length, licenseSha256: manifest.licenseSha256};
}
