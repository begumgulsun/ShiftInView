const test=require("node:test");
const assert=require("node:assert/strict");
const o=require("../lib/originality");
test("echo map separates explicit echo from independent reporting",()=>{
    const r=o.sourceIndependence([{
        sourceName:"A",sourceUrl:"https://a.com/x"
    },{
        sourceName:"B",sourceUrl:"https://b.com/y",syndicatedFromUrl:"https://a.com/x"
    },{
        sourceName:"C",sourceUrl:"https://c.com/z"
    }]);assert.equal(r.totalSources,3);assert.equal(r.independentChains,2);assert.ok(r.echoRatio>0);
});
test("source independence is cautious when attribution coverage is low",()=>{
    const r=o.sourceIndependence([{
        sourceUrl:"https://a.com"
    },{
        sourceUrl:"https://b.com"
    }]);assert.equal(r.independentChains,2);assert.equal(r.confidence,"low");
});
test("persistence distinguishes structural from flash",()=>{
    assert.equal(o.signalPersistence([4,3,3,2],[8,7,6,5]).status,"structural");assert.equal(o.signalPersistence([8,1,0,0],
    [10,2,0,0]).status,"flash");
});
test("expectation gap detects delay",()=>{
    const r=o.expectationGap("2027-04-01","2027-07-01","open",new Date("2027-01-01"));assert.equal(r.direction,"delayed");assert.ok(r.gapDays>=90);
});
test("impact links require explicit relation and carry evidence",()=>{
    const r=o.normalizeImpactLinks([{
        from:"NVIDIA",to:"Cloud pricing",relation:"may increase capacity",confidence:.7
    }],"a1");assert.equal(r.length,1);assert.deepEqual(r[0].evidenceArticleIds,["a1"]);
});
test("unresolved question normalizer accepts strings and objects",()=>{
    const r=o.normalizeQuestions(["When will it ship?",{
        question:"What is the price?"
    }]);assert.equal(r.length,2);
});
test("claim evolution detects strengthened certainty without calling it false",()=>{
    const rows=o.claimEvolution(["The company will launch in 2027"],[{
        claim:"The company is considering a launch in 2027",articleId:"a1",sourceName:"Primary"
    }]);assert.equal(rows.length,1);assert.ok(rows[0].changeTypes.includes("certainty_strengthened"));assert.ok(rows[0].confidence>0.4);
});
test("claim evolution detects changed numbers or dates",()=>{
    const rows=o.claimEvolution(["Capacity target is 200 units by Q4 2027"],[{
        claim:"Capacity target is 100 units by Q2 2027",articleId:"a1"
    }]);assert.equal(rows.length,1);assert.ok(rows[0].changeTypes.includes("numeric_changed"));assert.ok(rows[0].changeTypes.includes("date_changed"));
});
test("information yield penalizes high-volume echo with few new facts",()=>{
    const r=o.informationYield({
        articleCount:64,claimOccurrences:80,uniqueNovelClaims:4,independentChains:3,echoRatio:.8
    });assert.equal(r.informationYieldLabel,"low");assert.ok(r.estimatedNoiseRatio>.7);assert.equal(r.articlesPerNewFact,
    16);
});
test("knowledge freshness only ages time-sensitive claims automatically",()=>{
    const now=new Date("2027-06-01");const aged=o.knowledgeFreshness({
        latestEvidenceAt:"2027-01-01",timeSensitive:true,now
    });const stable=o.knowledgeFreshness({
        latestEvidenceAt:"2027-01-01",timeSensitive:false,now
    });assert.equal(aged.status,"aging");assert.equal(stable.status,"current");
});
test("explicit superseded and disputed states win over age heuristics",()=>{
    assert.equal(o.knowledgeFreshness({
        explicitStatus:"superseded",latestEvidenceAt:"2027-05-01",now:new Date("2027-06-01")
    }).status,"superseded");assert.equal(o.knowledgeFreshness({
        explicitStatus:"disputed",latestEvidenceAt:"2027-05-01",now:new Date("2027-06-01")
    }).status,"disputed");
});
test("attention-information gap flags attention-heavy low-yield coverage",()=>{
    const r=o.attentionInformationGap({
        articleCount:64,informationYieldScore:.18,independentChains:2,signalScore:4,persistenceScore:.2
    });assert.equal(r.label,"attention_heavy_low_yield");assert.ok(r.gap<0);assert.ok(r.whatWouldChangeAssessment.length);
});
test("attention-information gap cautiously spots high-information low-coverage signals",()=>{
    const r=o.attentionInformationGap({
        articleCount:3,informationYieldScore:.9,independentChains:3,signalScore:9,persistenceScore:.8,primarySourceAvailable:true
    });assert.equal(r.label,"potentially_undercovered_high_signal");assert.ok(r.informationScore>r.attentionScore);assert.match(r.caveat,
    /configured source universe/i);
});
test("as-of summary is deterministic and contains only supplied knowledge state",()=>{
    const r=o.asOfSummary({
        cluster:{
            title:"X",signalScore:8,sourceCount:4
        },sourceIndependence:{
            independentChains:2
        },informationYield:{
            informationYieldScore:.6
        },openQuestions:3
    });assert.equal(r.title,"X");assert.equal(r.independentChains,2);assert.equal(r.openQuestions,3);assert.equal(r.signalScore,
    8);
});
test("narrative evolution reports coverage-frame transitions without sentiment claims",()=>{
    const r=o.narrativeEvolution([{
        id:"a",publishedAt:"2026-01-01",title:"New benchmark improves model throughput"
    },{
        id:"b",publishedAt:"2026-01-02",title:"Regulators examine the new AI model"
    }]);assert.equal(r.status,"observed");assert.ok(r.dominantFrames.length>=1);assert.match(r.caveat,/coverage emphasis/i);
});
test("signal roles distinguish primary, independent and echo coverage",()=>{
    const roles=o.signalRoleLabels([{
        id:"p",sourceType:"primary",sourceUrl:"https://company.com/post",publishedAt:"2026-01-01"
    },{
        id:"i",sourceType:"secondary",sourceUrl:"https://news.com/x",publishedAt:"2026-01-02"
    },{
        id:"e",sourceType:"secondary",sourceUrl:"https://blog.com/y",attributionUrl:"https://news.com/x",publishedAt:"2026-01-03"
    }],{
        chains:[{
            rootDomain:"news.com"
        },{
            rootDomain:"company.com"
        }],noveltyByArticle:{
            p:.8,i:.5,e:.01
        }
    });assert.ok(roles.p.includes("PRIMARY_SOURCE"));assert.ok(roles.i.includes("EARLIEST_INDEPENDENT_REPORT"));assert.ok(roles.e.includes("ECHO"));
});
test("evidence gaps identify independence and primary-source gaps without political labels",()=>{
    const r=o.evidenceGaps({
        sourceCount:8,primarySourceAvailable:false,independentChains:1,attributionCoverage:.1,agreementStatus:"broad agreement",
    sourceTypes:["secondary"],eventType:"Research"
    });assert.ok(r.some(x=>x.type==="independence_gap"));assert.ok(r.some(x=>x.type==="primary_source_gap"));assert.ok(r.some(x=>x.type==="technical_evidence_gap"));
});
test("analysis lens keeps balanced as default and does not alter facts",()=>{
    const r=o.analysisLenses([{
        id:"a",sourceName:"S",claims:["Revenue could grow if costs fall","A benchmark reports lower latency","Regulators may require approval"]
    }]);assert.equal(r.defaultLens,"balanced");assert.equal(r.lenses.balanced.length,3);assert.ok(r.lenses.technical.length);assert.ok(r.lenses.regulatory.length);
});
test("surprise audit refuses to invent a missing historical expectation",()=>{
    const r=o.surpriseAudit({
        observed:"Launch moved to Q4"
    });assert.equal(r.status,"insufficient_data");assert.match(r.caveat,/not invent/i);
});
test("surprise audit compares captured expected vs observed state",()=>{
    const r=o.surpriseAudit({
        expected:"Launch in Q2",observed:"Launch in Q4",gapDirection:"delayed",gapDays:92,missingEvidence:["Direct company update"]
    });assert.equal(r.status,"observed_divergence");assert.equal(r.divergence,"delayed");assert.equal(r.gapDays,92);
});
test("longitudinal consistency detects cross-story polarity and target changes",()=>{
    const r=o.longitudinalConsistency([{
        claim:"The company will launch 200 units in Q4 2027"
    }],[{
        claim:"The company will not launch 100 units in Q2 2027",articleId:"old",clusterId:"c0"
    }]);assert.equal(r.status,"observed");assert.ok(r.comparisons[0].changeTypes.includes("numeric_changed"));assert.ok(r.comparisons[0].changeTypes.includes("date_changed"));assert.equal(r.comparisons[0].contradiction,
    true);
});
test("competing hypotheses require explicit linked evidence",()=>{
    const r=o.competingHypotheses([{
        label:"Supply constraint",evidenceFor:["a1"],evidenceAgainst:["a2"]
    },{
        label:"No evidence"
    }]);assert.equal(r.hypotheses.length,1);assert.equal(r.hypotheses[0].status,"contested");
});
test("trajectory break compares captured states rather than inventing a baseline",()=>{
    const r=o.trajectoryBreak([{
        signalScore:3,persistenceStatus:"steady",independentChains:2,openQuestions:5,capturedAt:"2026-01-01"
    },{
        signalScore:3.5,persistenceStatus:"steady",independentChains:2,openQuestions:5,capturedAt:"2026-02-01"
    },{
        signalScore:8,persistenceStatus:"structural",independentChains:6,openQuestions:1,capturedAt:"2026-03-01"
    }]);assert.equal(r.breakDetected,true);assert.ok(r.reasons.length>=2);
});
