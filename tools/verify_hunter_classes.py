"""Strict raw inventory for the focused native class component; not full acceptance."""
import argparse
import hashlib
import json
from pathlib import Path
import re
import xml.etree.ElementTree as ET

EXPECTED = {
    'firsttrialbonescompletesonlyafterthreepaidrootsandeightrealdefeats',
    'rangerclassslipstreamfollowsfreshnativemovementandpaysonce',
    'rangerslipstreamrejectsstaleorforeignnativeintentwithoutpayment',
    'actualmageareadamageneedsnoretiredkindleorchainedcolumngrant',
    'actualmagecinderhitswithoutrevivingretiredpillarsorchangingterrain',
    'actualmagefrozengroundownsitsrootandretiredterracescannotreplaceit',
    'airbornegapandblockedgroundneverrestoreretiredfaultentitlement',
    'amiddlesilhouettecannotreviveretiredfaultcellsorblockanopenmagespear',
    'anearlysilhouettecannotreviveretiredfaultcellsorblockanopenmagespear',
    'archivedprimordialandwarmthcannotrecycleactualmagedomainsorhealforfree',
    'crowdednativemagedomainkeepsitsactualeighttargetpulseboundandnaturallyexpires',
    'earnedclassownercleanupstillworkswhileretiredtreasurynetcannotresume',
    'exactearnedclasscontrollercancellationstillworkswhileretiredtreasurynetstaysunavailable',
    'invalidtreasurymodesandcopiedoldstagesbothfailbeforeworldadmission',
    'lowandfullreservesneverauthorizeretiredtreasurydominionoritsupkeep',
    'missinggroundcannotauthorizeaninvisibleretiredfaultduringactualmagespellwork',
    'nativemagedomainsneverreviveretiredprimordialupkeepacrossrealoccupiedwindows',
    'nativemagefireprojectilecannotdamageorigniteafireimmunetarget',
    'nativemagefirespellspreservefireimmunityandnativepartysafetywithoutretiredcolumns',
    'nativemageresourcesgateitsownspellwhileretiredwarmthandprimordialstaydenied',
    'nativemagestonespearpreservespartyalliesandterrainwithoutretiredgroundcells',
    'nativetankprotectionisfiniteandretiredfirebreakcannotleaveaninvisibleward',
    'obstructedretiredaperturescannotchargeandactualnativeclasssourcesremainindependent',
    'overlappingnativemagedomainskeeprecoveryandcontrolownershiponrealticks',
    'repeatedretiredshuttercommandscannotcreateaguardorconsumenativeclassresources',
    'retiredashcannotreplaceforeignpotionsacrossrealentryexitandclasscleanupwindows',
    'retiredkindlecannotoverwriteanactualearnedsoulwardencontrollease',
    'retiredtreasurynetcannottunnelcoverandactualmageprojectilesrespectthesamewall',
    'retiredtreasuryraincannotharmpartyallieswhileactualmageareadamageremainspaid',
    'earnedevolutionwolvesdealattributeddamageandleavenopersistentpetsordrops',
    'nativehealerrestoresthewoundedpartywithoutrevivingretireddeer',
    'engineimagebodiessharecapacitywithoutgrantingretiredclassskills',
    'cancelednativemageadmissionpaysnothingandretiredimagesneverjoin',
    'actualmagedamageagainstengineimagescannotrevivearchivedresearch',
    'nativetankpreventioncannotrevivearchivedcrystalresearch',
    'nativetankpreventioncannotrevivearchivedearthresearch',
    'exactcontrollerdiscardduringdamagecannotcreatepostcleanupcontrol',
    'ownercontrollerclearduringdamagecannotcontinuetheremainingvictims',
    'sourceretiredinsideworldjoincannotescapeitspendingreservation',
    'nativeresourcewritercannoteraseaninitializedportfolio',
    'nativemagehitspreservearchivedlavawithoutindependentprogression',
    'nativemagecinderhitspreservearchivedfirewithoutindependentprogression',
    'meteorimpactwaitsfortherealdashdestination',
    'canceleddashcannotleaveadeferredimpactbehind',
    'applicableforeigncarriercannotkeepownedhiddencontributionaftercancel',
    'restorationvetothennewforeigncarrierretainstheolderforeigncontribution',
    'cancelinsidenativeaddcannotreviveownedeffectorloseforeigncontribution',
    'enabledbatchallowsrealpaidopponenttetherafterlogin',
    'disabledbatchrejectsthesamenativeplayercastwithoutpayment',
    'incompatiblenestedbatchisrejectedwithoutchangingnativepolicy',
    'prisondeniespaidabilitydeparturebutpreserveswalkingandnativeadmintravel',
    'prisonchecksarrivalandrespectsfullnativeresistance',
    'realnativebonehitsearnindividualmasterybutmissesandtemporaryvictimsdonot',
    'nativefrostlancehitsearncontrolwhilemissesandtemporaryvictimsdonot',
    'freshnativeclassstoragenevercreatesindependentprogressionorclaims',
    'nativenpcsteplookupusesthewholeclassandrejectsretiredorcopiedsteps',
    'survivalcosmeticsareownedanddonotchangenativeprogress',
    'appearancepersistsandunknownversionsarepreserved',
    'editordraftisatomicandrejectsstalebaseline',
    'sequentialnativejobownerskeepindependentcapturedpalettes',
    'shortcutcosmeticusesvalidatedendpointsandcapturedcolor',
    'eyepreferencesareownedandpersistwithoutchangingprogress',
    'authoredblasterlayoutsuseboundedsharedsimulationthroughsixtyfournodes',
    'blasterminationusesactualstaggeredmovingclippedrays',
    'counterrequiresrealhostileinterceptionandstopswithitslease',
    'wallusesonecontrollerwithtwentyfouranimatednodeposesandonenativecost',
    'wallclipsatterrainandprotectsanally',
    'unearnedwallandcanceledallocationleavenativeresourcesuntouched',
    'pendingmetadatawaitsforanativeclassratherthananindependentnpcdraw',
    'unknownstagedfamilyremainsarchivedwithoutreplacingthenativeclass',
    'legacyfamilypotentialandnativecooldownmigrateonlyonce',
    'everyordinaryrunestonehasnativereciperegistryandpaidlearning',
    'learnedtechniqueusesnativemanaandsharedcooldownacrossgrades',
    'exceptionalskillsrequirepaidprerequisitechainandhavenorecipe',
    'nativedecisioncastswithoutplayermanaandchargesfatigueonce',
    'selectiondoesnotstarveunusedclassprojectilebehindarecentability',
    'tacticalclassselectionprefersanareaagainstarealhostilecluster',
    'ironbodyselectionrequiresnativeclassquestandtheoriginalnativeclaim',
    'plagueselectionrequiresnativeclassquestandtheoriginalnativeclaim',
    'creationselectionrequiresnativeclassquestandtheoriginalnativeclaim',
    'voidselectionrequiresnativeclassquestandtheoriginalnativeclaim',
    'retiredfamilycontrolcommandscannotacquireorresumearchivedprogress',
    'firstuseexplainsawakeningwithoutgrantingprogress',
    'operatorpermissioncannotimpersonatetheworldowner',
    'classreconciliationusesnativeslotsandpreservesnativeprogress',
    'statusexplainsnativeslotsmodesandcooldowns',
    'statuspreservesunknownsavedfamilyandunslottedskills',
    'diagnosticclasscastusesnativemanacooldownandclass',
    'levelfortytrialcountsusefulpaidboneoutcomeswithoutrefill',
    'rareclassadvancementrequiresearnednativejobandkeepslegacydata',
    'nativeclasskitsdonotassignanindependentpowerfamily',
    'retiredskillsarearchivedbeforenativeslotsarecleared',
    'classchangesrevokeoldskillswithoutdrawingpowers',
    'healerskillpaysnativemanaonceandkeepsitscooldown',
    'retiredskillarchivesurvivesactualsaveanddeathclone',
    'unreadablemigrationarchivenevererasesoriginalnativeskills',
    'managednpckitsfollownativeclassratherthanarchivedfamily',
    'runetechniquesrespectclassandpreserveearnedskillsanditems',
    'areceiptfollowsrealpaymentandcooldownwithoutarecentcastcache',
    'crawloverlapdoesnotburnnativepowercooldown',
    'executorexceptionandreentrantsessionrevocationpublishnothing',
    'failedspendafterreentrantresourcechangerunsnodeferredwork',
    'guardoverlapdoesnotburnnativepowercooldown',
    'losingnativespectatoreligibilitywithoutchangingsessioncannotmint',
    'nestednativecastsuseexactcontextsandfinallyclearbothscopes',
    'ownedsummonintelligencedieswithpaidleaseandnevercloneslearning',
    'ownedsummonintelligencelearnsonlyactualvisiblecommittedattacks',
    'qualifiedobservationrequiresbothnativeentryandcommitboundary',
    'qualifiedobserversrunbeforedeferredworkmovesthesource',
    'subscriptionsarefiniteandanexpiredobservercannotwitness',
    'truenoeffectreturnisnotapaiduseandcannotleavependingstate',
    'zeromanaandunlearnedrefusalscannotpublish',
    'dependentactionwithoutanownedprerequisitedoesnotpay',
    'failedcontrolledcastsetupcleanspaidstatewithoutrefundoraction',
    'failedsetupcleansupbeforeanynativepayment',
    'noprerequisitesetupalsorunsonceacrossfinalreadinessretries',
    'plansarecanonicalsamefamilynonrecursiveandbounded',
    'realpaidpreparationsurvivesuntildependentnativerecall',
    'reviewedmovementmetadataisscopedwithoutgrantingruntimenpcintent',
    'setuprunsoncebeforepaidprerequisiteandsurvivesreadinessretries',
    'allepicoutcomesandarchivedfamilieskeepretiredguardenergyunavailable',
    'confirmedepicguardpreservesnativeresultwithoutrevivingretiredenergy',
    'nativeabsorptioncannotreviveretiredchargeorprogress',
    'nativedodgerejectsexhaustedstaminaandexecuteswithrealcost',
    'nativelatecancellationcannotreviveretiredchargeorprogress',
    'nativerearhitresolutionbypassesfrontguardanddoesnotcreditkinetic',
    'nativetankparryusesnativewindowandstaminawithoutretiredenergy',
    'nativetankswordguardresolvesblockeddamagespendsstaminawithoutretiredenergy',
    'nestednativehitcannotcreatearetiredchargereceipt',
    'retiredchargedenialleavesordinarynativemeleeandprogressuntouched',
    'boneprojectilesrespectpartymembersandstillhithostiles',
    'chargedbeamfiresonceandstopsatwalls',
    'nativebonecaststopsatsolidwall',
    'nativeclassandarchivedfamiliessurviveactualsaveanddeathclone',
    'nativefighterstrikecannotreachinflatedhitboxesbehindthinwalls',
    'nativetankguardcannotaccumulateorreleaseretiredkineticenergy',
    'orbitingspiritbladescannotlaunchbeyondthinwalls',
    'pendingbeamscannotsurvivelogoutdimensionchangeordeath',
    'shortcutrequiressupportedcleargroundbeforethewall',
    'actualearnedshadowrootsblockuntilnativeownercleanup',
    'delayedportalreturnkeepsearnedjobsourceacrossnativeclasschangeandonepayment',
    'earnedshadowconfusionblocksandcleanuprestoresoriginalnativeai',
    'invalidoroffthreadcontextfailsclosedwithoutreadingcontrolmaps',
    'nativedashownsmotionearnedportalsdonotandretiredphasecannotbypassclass',
    'naturalnoaiismovablebutsourceownedresidualtagsfailclosedwithoutrepair',
    'residualbindingmodifierblockswithoutbeingremovedbythequery',
    'revokeddelayedleasecannotmovecreditorchargeitsformerowner',
    'monsterintelligencedodgespaidbeamthroughordinarynavigation',
    'monsterintelligencelearnsactualpaidblastercueonceandkeepsocclusion',
    'monsterintelligencerespectsactualpaidcontrolandnativecooldown',
    'auradomainandautomaticdefenseexpire',
    'barrierreducesactualincomingdamageandcleanuprestoresit',
    'cleanuppreserveslongerweakerexternalpotionandpreexistingsources',
    'cleanuppreservesstrongerexternalpotionwithoutrevivingourhiddeneffect',
    'cleanupremovesanuncontestedowneddebuff',
    'constructspamhitsbudgetbeforeallocatingmoreentities',
    'existingswingdeclinesonlythecosmeticcue',
    'failedcontrolandotherfamiliesproducenosansgesture',
    'nativedebuffandareauserealeffectsandtargetlimits',
    'npcpotentialpersistswithoutinventedmana',
    'realnativecastkeepsonepaymentandcueexpireswithoutchangingbody',
    'sourcecleanupandnewcastdonotsharecuegeneration',
    'summonsaretemporaryandsavedcopiescannotreturn',
    'transformationrevertsandduplicatebuffcannotleak',
    'allthreenativeformshitandreturnwithoutresettingearnedcharge',
    'explicitnativereleaseandresetstayauthoritative',
    'nativereconciliationrejectsmalformedmissingandotherownedclaims',
    'nativeselectionrequirescertificateandneverdirectlygrantsorreplacesjob',
    'paidosteoforgefollowsactualshortcutwithoutchangingnativeidentity',
    'skeletalcounterrequiresrealnativeparryandempowersonlyonecommittedhit',
}

def verify(report):
    raw = Path(report).read_bytes()
    root = ET.fromstring(raw)
    cases = root.findall('.//testcase')
    names = [case.get('name', '').lower() for case in cases]
    if len(cases) != len(EXPECTED) or set(names) != EXPECTED:
        raise ValueError(f'Expected every exact native class case once; observed {names}')
    if any(root.findall('.//' + kind) for kind in ('failure', 'error', 'skipped')):
        raise ValueError('A class case failed, errored or was skipped')
    for node in root.iter():
        for key in ('failures', 'errors', 'skipped'):
            if int(node.get(key, '0')) != 0:
                raise ValueError('A native summary reports failed or skipped cases')
    return {'native_cases': sorted(names), 'raw_sha256': hashlib.sha256(raw).hexdigest()}

def main():
    parser = argparse.ArgumentParser()
    parser.add_argument('--source', required=True)
    parser.add_argument('--report', type=Path, required=True)
    parser.add_argument('--output', type=Path, required=True)
    args = parser.parse_args()
    if not re.fullmatch('[0-9a-f]{40}', args.source):
        raise ValueError('An exact source commit is required')
    result = verify(args.report)
    result.update(schema=1, source=args.source, status='passed', qualification=False,
                  scope='Focused native class component only; full regression, rendered, transit and release gates remain required')
    args.output.parent.mkdir(parents=True, exist_ok=True)
    args.output.write_text(json.dumps(result, indent=2) + '\n')
    print(json.dumps(result))

if __name__ == '__main__':
    main()
