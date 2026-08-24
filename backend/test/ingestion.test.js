"use strict";
const test=require("node:test");
const assert=require("node:assert/strict");
const i=require("../lib/ingestion");
test("canonical URL removes tracking and fragment deterministically",()=>{
    assert.equal(i.canonicalizeUrl("https://Example.com/a/?utm_source=x&b=2&a=1#frag"),"https://example.com/a?a=1&b=2");
});
test("stable id is stable for tracking variants",()=>{
    assert.equal(i.stableArticleId("https://example.com/x?utm_source=a"),i.stableArticleId("https://example.com/x"));
});
test("RSS and Atom normalize into one article contract",()=>{
    const rss=`<rss><channel><item><title>Launch</title><link>https://example.com/a?utm_source=rss</link><description><![CDATA[<b>Summary</b>]]></description><pubDate>Mon, 10 Aug 2026 10:00:00 GMT</pubDate></item></channel></rss>`;const rows=i.parseFeed(rss,
    {
        id:"ex",displayName:"Example",sourceType:"primary"
    });assert.equal(rows.length,1);assert.equal(rows[0].title,"Launch");assert.equal(rows[0].canonicalUrl,"https://example.com/a");assert.equal(rows[0].sourceType,
    "primary");
});
test("source registry requires explicit ingestion approval and https",()=>{
    assert.equal(i.validateSourceConfig({
        enabled:true,ingestionAllowed:true,feedUrl:"https://example.com/rss"
    }).ok,true);assert.equal(i.validateSourceConfig({
        enabled:true,ingestionAllowed:false,feedUrl:"https://example.com/rss"
    }).ok,false);assert.equal(i.validateSourceConfig({
        enabled:true,ingestionAllowed:true,feedUrl:"http://example.com/rss"
    }).ok,false);
    assert.equal(i.validateSourceConfig({ enabled:true, ingestionAllowed:true, feedUrl:"https://example.com/rss", qualityTier:"core" }).ok,true);
    assert.equal(i.validateSourceConfig({ enabled:true, ingestionAllowed:true, feedUrl:"https://example.com/rss", qualityTier:"unknown" }).ok,false);
});
test("Atom alternate links are normalized",()=>{
    const atom=`<feed><entry><title>Research update</title><link rel="alternate" href="https://example.com/research?utm_medium=x"/><summary>New result</summary><updated>2026-08-10T12:00:00Z</updated></entry></feed>`;const rows=i.parseFeed(atom,
    {
        id:"atom",displayName:"Example"
    });assert.equal(rows.length,1);assert.equal(rows[0].canonicalUrl,"https://example.com/research");
});

test("RSS media images are preserved for visual cards",()=>{
    const rss=`<rss xmlns:media="http://search.yahoo.com/mrss/"><channel><item><title>Visual update</title><link>https://example.com/visual</link><description>Summary</description><media:content url="https://cdn.example.com/visual.jpg" medium="image"/></item></channel></rss>`;
    const rows=i.parseFeed(rss,{id:"visual",displayName:"Example"});
    assert.equal(rows.length,1);
    assert.equal(rows[0].imageUrl,"https://cdn.example.com/visual.jpg");
});
