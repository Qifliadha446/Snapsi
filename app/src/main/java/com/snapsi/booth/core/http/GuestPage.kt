package com.snapsi.booth.core.http

/**
 * The guest's download page (F18 phase 3b design): event name as title, swipeable carousel, "n of total"
 * counter, thumbnail strip, a download button for the current item and "download all" (sequential, D62).
 * Self-contained HTML (no external assets), works on iOS Safari and Android Chrome.
 */
object GuestPage {
    data class Item(val index: Int, val isVideo: Boolean, val fileName: String)

    data class Labels(
        val download: String = "Download this photo",
        val downloadAll: String = "Download all",
        val of: String = "of",
        val hint: String = "Tip: on iPhone, press and hold the photo and choose \"Save to Photos\".",
        val expired: String = "This link has expired. Ask the booth staff for a new one.",
        val notFound: String = "Not found",
        val welcome: String = "Snapsi photo booth",
    )

    fun escape(s: String): String = buildString(s.length) {
        for (c in s) when (c) {
            '&' -> append("&amp;")
            '<' -> append("&lt;")
            '>' -> append("&gt;")
            '"' -> append("&quot;")
            '\'' -> append("&#39;")
            else -> append(c)
        }
    }

    fun page(title: String, base: String, items: List<Item>, labels: Labels = Labels(), lang: String = "en"): String {
        val t = escape(title)
        val slides = items.joinToString("\n") { i ->
            if (i.isVideo) """<div class="s"><video src="$base/f/${i.index}" controls playsinline preload="metadata"></video></div>"""
            else """<div class="s"><img src="$base/f/${i.index}" alt="${i.index + 1}"></div>"""
        }
        val thumbs = items.joinToString("") { i -> """<img src="$base/t/${i.index}" data-i="${i.index}" alt="">""" }
        return """<!doctype html>
<html lang="$lang"><head><meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1">
<title>$t</title>
<style>
*{box-sizing:border-box}body{margin:0;font-family:system-ui,-apple-system,Roboto,sans-serif;background:#111;color:#fff;text-align:center}
h1{font-size:1.25rem;margin:16px}
.c{display:flex;overflow-x:auto;scroll-snap-type:x mandatory;-webkit-overflow-scrolling:touch}
.s{flex:0 0 100%;scroll-snap-align:center;display:flex;align-items:center;justify-content:center;padding:0 8px}
.s img,.s video{max-width:100%;max-height:70vh;border-radius:8px}
.n{margin:8px;opacity:.8}
.t{display:flex;gap:6px;overflow-x:auto;padding:8px}
.t img{height:56px;border-radius:4px;opacity:.6}.t img.on{opacity:1;outline:2px solid #fff}
a.b,button.b{display:block;margin:10px auto;padding:14px 20px;max-width:320px;border-radius:24px;border:0;background:#fff;color:#111;font-size:1rem;text-decoration:none;font-weight:600}
button.b2{background:#333;color:#fff}
p.h{font-size:.85rem;opacity:.7;margin:12px}
</style></head><body>
<h1>$t</h1>
<div class="c" id="c">
$slides
</div>
<div class="n"><span id="k">1</span> ${escape(labels.of)} ${items.size}</div>
<div class="t" id="t">$thumbs</div>
<a class="b" id="d" href="$base/d/0" download>${escape(labels.download)}</a>
${if (items.size > 1) """<button class="b b2" id="all">${escape(labels.downloadAll)}</button>""" else ""}
<p class="h">${escape(labels.hint)}</p>
<script>
var c=document.getElementById('c'),k=document.getElementById('k'),d=document.getElementById('d'),n=${items.size},cur=0;
var th=[].slice.call(document.querySelectorAll('#t img'));
function set(i){cur=i;k.textContent=i+1;d.href='$base/d/'+i;th.forEach(function(e,j){e.className=j==i?'on':''});}
c.addEventListener('scroll',function(){var i=Math.round(c.scrollLeft/c.clientWidth);if(i!=cur&&i>=0&&i<n)set(i);});
th.forEach(function(e){e.addEventListener('click',function(){var i=+e.getAttribute('data-i');c.scrollTo({left:i*c.clientWidth,behavior:'smooth'});set(i);});});
var a=document.getElementById('all');
if(a)a.addEventListener('click',function(){var i=0;(function next(){if(i>=n)return;var l=document.createElement('a');l.href='$base/d/'+i;l.download='';document.body.appendChild(l);l.click();l.remove();i++;setTimeout(next,900);})();});
set(0);
</script>
</body></html>"""
    }

    fun message(title: String, text: String, lang: String = "en"): String = """<!doctype html>
<html lang="$lang"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1"><title>${escape(title)}</title>
<style>body{margin:0;font-family:system-ui,-apple-system,Roboto,sans-serif;background:#111;color:#fff;text-align:center;padding:48px 16px}</style>
</head><body><h1>${escape(title)}</h1><p>${escape(text)}</p></body></html>"""
}
