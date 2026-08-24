"use strict";
const crypto = require("node:crypto");
let XMLParser = null;
try {
    ({
        XMLParser
    }
    = require("fast-xml-parser"));
}
catch (_) {
    /* constrained local smoke-test fallback below */
}
const TRACKING = /^(utm_.+|fbclid|gclid|mc_cid|mc_eid)$/i;
function cleanText(v,max=6000){
    return String(v??"").replace(/<script[\s\S]*?<\/script>/gi," ").replace(/<style[\s\S]*?<\/style>/gi," ").replace(/<[^>]+>/g,
    " ").replace(/\s+/g," ").trim().slice(0,max);
}
function asArray(v){
    return v==null?[]:Array.isArray(v)?v:[v];
}
function first(...xs){
    for(const x of xs){
        if(typeof x==="string"&&x.trim())return x.trim();
        if(typeof x==="number")return String(x);
    }
    return "";
}
function canonicalizeUrl(raw){

    try{
        const u=new URL(String(raw||"").trim());
        if(!["http:","https:"].includes(u.protocol))return "";
        u.hash="";
        for(const k of [...u.searchParams.keys()])if(TRACKING.test(k))u.searchParams.delete(k);
        u.searchParams.sort();
        if(u.pathname.length>1)u.pathname=u.pathname.replace(/\/+$/g,"");
        return u.toString();
    }
    catch{
        return "";
    }

}
function stableArticleId(url){
    const c=canonicalizeUrl(url);
    return c?crypto.createHash("sha256").update(c).digest("hex").slice(0,40):"";
}
function fingerprint(a){
    return crypto.createHash("sha256").update(JSON.stringify([a.title,a.summary,a.canonicalUrl,a.publishedAtIso,a.author,
    a.sourceName,a.sourceType,a.topics,a.entities,a.imageUrl])).digest("hex");
}
function linkOf(item){
    const link=item?.link;
    if(typeof link==="string")return link;
    if(Array.isArray(link)){
        const alt=link.find(x=>x?.["@_rel"]==="alternate")||link[0];
        return first(alt?.["@_href"],alt?.href);
    }
    return first(link?.["@_href"],link?.href,item?.guid,item?.id);
}
function imageOf(item,source){
    const candidates=[];
    const add=(v)=>{ if(typeof v==="string"&&v.trim())candidates.push(v.trim()); };
    const addObj=(v)=>{ if(!v)return; if(Array.isArray(v))v.forEach(addObj); else if(typeof v==="object") add(first(v?.["@_url"],v?.url,v?.["@_href"],v?.href)); else add(v); };
    addObj(item?.["media:content"]);
    addObj(item?.["media:thumbnail"]);
    const enclosure=item?.enclosure;
    asArray(enclosure).forEach(x=>{
        const type=String(x?.["@_type"]||x?.type||"").toLowerCase();
        if(!type||type.startsWith("image/")) add(first(x?.["@_url"],x?.url));
    });
    addObj(item?.image?.url);
    addObj(item?.image);
    addObj(item?.thumbnail);
    add(source?.defaultImageUrl);
    for(const raw of candidates){
        try{ const u=new URL(raw); if(u.protocol==="https:")return u.toString(); }catch{}
    }
    return "";
}
function parseDate(v){
    const d=new Date(v||0);
    return Number.isFinite(d.getTime())?d.toISOString():"";
}
function normalizeItem(item,source){
    const canonicalUrl=canonicalizeUrl(linkOf(item));
    const title=cleanText(first(item?.title?.["#text"],item?.title),500);
    if(!canonicalUrl||!title)return null;
    const summary=cleanText(first(item?.description,item?.summary?.["#text"],item?.summary,item?.["content:encoded"],item?.content?.["#text"],
    item?.content),1200);
    const publishedAtIso=parseDate(first(item?.pubDate,item?.published,item?.updated,item?.date));
    const author=cleanText(first(item?.author?.name,item?.author,item?.["dc:creator"]),300);
    const imageUrl=imageOf(item,source);
    const row={
        title,summary,imageUrl,sourceName:first(source.displayName,source.name,new URL(canonicalUrl).hostname),sourceUrl:canonicalUrl,
    canonicalUrl,sourceType:first(source.sourceType,"secondary"),topics:asArray(source.defaultTopics).map(String).filter(Boolean).slice(0,
    20),entities:asArray(source.defaultEntities).map(String).filter(Boolean).slice(0,20),publishedAtIso,author,ingestionSourceId:first(source.id)
    };
    return {
        ...row,articleId:stableArticleId(canonicalUrl),contentFingerprint:fingerprint(row)
    };
}
function fallbackTag(block,name){
    const m=new RegExp(`<${name}(?:\\s[^>]*)?>([\\s\\S]*?)<\\/${name}>`,`i`).exec(block);
    return m?m[1].replace(/^<!\\[CDATA\\[|\\]\\]>$/g,""):"";
}
function fallbackAttr(block,tag,attr){
    const m=new RegExp(`<${tag}[^>]*\\s${attr}=["']([^"']+)["'][^>]*>`,`i`).exec(block);
    return m?m[1]:"";
}
function parseFeedFallback(xml,source){
    const text=String(xml||"");
    const blocks=[...(text.match(/<item(?:\s[^>]*)?>[\s\S]*?<\/item>/gi)||[]),...(text.match(/<entry(?:\s[^>]*)?>[\s\S]*?<\/entry>/gi)||[])];
    return blocks.map(block=>normalizeItem({
        title:fallbackTag(block,"title"),link:fallbackTag(block,"link")||{
            "@_href":fallbackAttr(block,"link","href")
        },description:fallbackTag(block,"description"),summary:fallbackTag(block,"summary"),content:fallbackTag(block,"content"),
        "media:content":{"@_url":fallbackAttr(block,"media:content","url")},
        "media:thumbnail":{"@_url":fallbackAttr(block,"media:thumbnail","url")},
        enclosure:{"@_url":fallbackAttr(block,"enclosure","url"),"@_type":fallbackAttr(block,"enclosure","type")},
    pubDate:fallbackTag(block,"pubDate"),published:fallbackTag(block,"published"),updated:fallbackTag(block,"updated"),author:fallbackTag(block,
    "author")
    },source)).filter(Boolean);
}
function parseFeed(xml,source={
}){
    if(!XMLParser)return parseFeedFallback(xml,source);
    const parser=new XMLParser({
        ignoreAttributes:false,attributeNamePrefix:"@_",trimValues:true,parseTagValue:false
    });
    const doc=parser.parse(String(xml||""));
    const rss=asArray(doc?.rss?.channel?.item);
    const atom=asArray(doc?.feed?.entry);
    return [...rss,...atom].map(x=>normalizeItem(x,source)).filter(Boolean);
}
function validateSourceConfig(source){
    if(!source||source.enabled===false||source.ingestionAllowed!==true)return {
        ok:false,reason:"source disabled or ingestion not approved"
    };
    try{
        const u=new URL(source.feedUrl);
        if(u.protocol!=="https:")return {
            ok:false,reason:"feed must use https"
        };
        const host=u.hostname.toLowerCase();
        const allowed=String(source.allowedHost||host).toLowerCase();
        if(host!==allowed)return {
            ok:false,reason:"feed host does not match allowedHost"
        };
        if(host==="localhost"||host.endsWith(".local")||/^127\./.test(host)||/^10\./.test(host)||/^192\.168\./.test(host)||/^169\.254\./.test(host)||/^172\.(1[6-9]|2[0-9]|3[01])\./.test(host))return {
            ok:false,reason:"private/local host not allowed"
        };
        const allowedTypes=new Set(["secondary","primary","government","research","company_announcement"]);
        const allowedTiers=new Set(["core","standard","experimental"]);
        if(source.qualityTier&&!allowedTiers.has(String(source.qualityTier)))return {
            ok:false,reason:"unsupported qualityTier"
        };
        if(source.sourceType&&!allowedTypes.has(String(source.sourceType)))return {
            ok:false,reason:"unsupported sourceType"
        };
        return {
            ok:true,host,maxItems:Math.max(1,Math.min(Number(source.maxItems||25),50))
        };
    }
    catch{
        return {
            ok:false,reason:"invalid feed URL"
        };
    }
}
async function fetchFeed(source){
    const v=validateSourceConfig(source);
    if(!v.ok)throw new Error(v.reason);
    const response=await fetch(source.feedUrl,{
        headers:{
            "user-agent":"ShiftInViewFeedIngestor/1.0 (+portfolio research project)"
        },signal:AbortSignal.timeout(8000),redirect:"follow"
    });
    if(!response.ok)throw new Error(`feed HTTP ${response.status}`);
    const finalUrl=new URL(response.url);
    if(finalUrl.protocol!=="https:"||finalUrl.hostname.toLowerCase()!==v.host)throw new Error("feed redirected outside allowed host");
    const declared=Number(response.headers.get("content-length")||0);
    if(declared>2_000_000)throw new Error("feed too large");
    const text=await response.text();
    if(text.length>2_000_000)throw new Error("feed too large");
    return parseFeed(text,{
        ...source,id:source.id
    }).slice(0,v.maxItems);
}
module.exports={
    canonicalizeUrl,stableArticleId,fingerprint,parseFeed,validateSourceConfig,fetchFeed
};
