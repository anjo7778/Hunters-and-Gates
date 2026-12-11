"""Class inventory fragment of full rendered acceptance.

This does not validate PNGs, useful gameplay, native qualification, performance,
transport, save/rejoin or publication. The complete original reader owns those.
"""
from hunter_class_contract import MODEL, inventory, verify_admission, verify_retirement
from family_evidence import NATIVE_ADMISSION_DENIALS, NPC_ONLY_CAPABILITIES, require_legacy_mode_denials

LEGACY_ACTIVE=frozenset(('bone_barrage','shortcut','gaster_blaster','spirit_arsenal'))


def verify(catalog,result,source,fingerprint):
    if type(result) is not dict or type(result.get('schema')) is not int or result.get('schema')!=2 \
            or result.get('status')!='passed' or result.get('verification_scope')!='full' \
            or result.get('character_system')!=MODEL or catalog.get('character_system')!=MODEL \
            or result.get('source_commit')!=source or result.get('catalog_sha256')!=fingerprint:
        raise ValueError('Full class rendered inventory requires exact source, catalogue, model and schema2')
    active,retired=inventory(catalog)
    denied=result.get('family_native_qualification_denied')
    if type(denied) is not dict or any(key not in active or key not in NATIVE_ADMISSION_DENIALS
            or type(value) is not dict or value.get('reason')!=NATIVE_ADMISSION_DENIALS[key] for key,value in denied.items()):
        raise ValueError('Only exact original native qualification gates can substitute a denial for gameplay')
    require_legacy_mode_denials(active,denied)
    required=set(active)-set(NPC_ONLY_CAPABILITIES)-set(denied)
    proofs=result.get('class_admission')
    verify_admission(proofs,required,active)
    # This is one actual integrated-client owner. An NPC or unrelated synthetic
    # player cannot fill a missing ordinary/advanced player technique.
    if len({proof['owner_uuid'] for proof in proofs.values()})!=1:
        raise ValueError('Class gallery proofs must belong to the same actual client player')
    verify_retirement(result.get('retired_class_denied'),retired)
    gallery=required-LEGACY_ACTIVE
    casts=result.get('family_native_casts');gameplay=result.get('family_gameplay')
    if type(casts) is not list or any(type(key) is not str for key in casts) \
            or len(casts)!=len(gallery) or set(casts)!=gallery or type(gameplay) is not dict or set(gameplay)!=gallery:
        raise ValueError('Every eligible nonlegacy class/job technique still requires its own paid native gameplay')
    shots=result.get('screenshots')
    if type(shots) is not dict or any(prefix+key in shots for key in retired for prefix in ('family_','firing_','active_','flight_')):
        raise ValueError('Retired techniques cannot substitute successful gallery frames for negative admission')
    return {'character_system':MODEL,'player_admission':len(required),'retired_denied':len(retired),
            'native_qualification_denied':len(denied),'gallery_paid_gameplay':len(gallery)}
