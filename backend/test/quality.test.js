"use strict";
const test=require("node:test");
const assert=require("node:assert/strict");
const q=require("../lib/quality");
test("cluster score rises with semantic and entity agreement",()=>{
    const low=q.clusterScore({
        titleScore:.3,summaryScore:.2,topicScore:.2,entityScore:0,timeScore:1,sameDomain:0,semantic:.1
    });const high=q.clusterScore({
        titleScore:.8,summaryScore:.6,topicScore:.7,entityScore:.8,timeScore:1,sameDomain:0,semantic:.9
    });assert.ok(high>low);assert.ok(high<=1);
});
test("signal score exposes versioned components",()=>{
    const x=q.signalScore({
        importance:3,coverageCount:5,independentChains:3,primary:true,agreementStatus:"broad agreement",structuredEvidence:3
    });assert.equal(x.modelVersion,q.MODEL_VERSION);assert.ok(x.score>3);assert.ok(x.components.primarySource>0);
});

test("raw coverage cannot masquerade as independent reporting",()=>{
    const echoHeavy=q.signalScore({
        importance:2,coverageCount:20,independentChains:1,primary:false,agreementStatus:"broad agreement",structuredEvidence:2
    });
    const independentlyCorroborated=q.signalScore({
        importance:2,coverageCount:5,independentChains:4,primary:false,agreementStatus:"broad agreement",structuredEvidence:2
    });
    assert.ok(independentlyCorroborated.score>echoHeavy.score);
    assert.equal(echoHeavy.components.agreement,0);
    assert.ok(echoHeavy.components.coverageBreadth<=q.SIGNAL_WEIGHTS.coverageBreadthCap*q.SIGNAL_WEIGHTS.coverageBreadthPerSource);
});
test("information delta separates novel from repeated claims",()=>{
    const d=q.informationDelta(["Model supports 1 million token context","API price is $2 per million tokens"],["The model supports a one million token context window"]);assert.equal(d.claimCount,
    2);assert.ok(d.novelClaims.some(x=>x.includes("API price")));
});
test("information delta preserves non-ASCII letters in source-language claims",()=>{
    const d=q.informationDelta(
        ["Şirket üretimi artırıyor"],
        ["Şirket üretimi artırıyor"]
    );
    assert.equal(d.novelClaims.length,0);
    assert.equal(d.repeatedClaims.length,1);
});
test("consensus drift distinguishes strengthening and weakening",()=>{
    assert.equal(q.consensusDrift("mixed","broad agreement"),"strengthened");assert.equal(q.consensusDrift("broad agreement",
    "mixed"),"weakened");assert.equal(q.consensusDrift("partial agreement","partial agreement"),"stable");
});
test("Brier score rewards calibrated correct prediction",()=>{
    assert.ok(q.brierScore(.9,true)<q.brierScore(.6,true));assert.equal(q.brierScore(1,true),0);
});
test("binary metrics calculate precision recall F1",()=>{
    const m=q.binaryMetrics([{
        score:.9,label:true
    },{
        score:.8,label:true
    },{
        score:.7,label:false
    },{
        score:.1,label:false
    }],.62);assert.equal(m.tp,2);assert.equal(m.fp,1);assert.ok(m.f1>0.7);
});

test("automatic extractive claims are down-weighted until reviewed",()=>{
    const r=q.structuredEvidenceWeight([
        { claims:["Reviewed fact"], semanticEnrichment:{generatedClaimCount:0}},
        { claims:["Automatic fact A","Automatic fact B"], semanticEnrichment:{generatedClaimCount:2}},
    ]);
    assert.equal(r.reviewedUniqueClaims,1);
    assert.equal(r.automaticUniqueClaims,2);
    assert.equal(r.weighted,1.7);
});

test("low-confidence automatic agreement cannot boost signal agreement",()=>{
    assert.equal(q.agreementStatusForScoring("broad agreement","low"),"insufficient data");
    assert.equal(q.agreementStatusForScoring("broad agreement","high"),"broad agreement");
});
