"""Tests for extractor hardening on weak-markup pages."""

from app.content import extract_semantic_blocks, block_text


XKCD_STYLE_HTML = b"""<!doctype html>
<html>
  <head><title>xkcd: Python</title></head>
  <body>
    <div id="top">
      <a href="/">xkcd</a>
      <ul class="comicNav">
        <li><a href="/1/"><</a></li>
        <li><a href="/2/">></a></li>
        <li><a href="/random/">Random</a></li>
      </ul>
    </div>
    <div id="comic">
      <img src="//imgs.xkcd.com/comics/python.png"
           alt="Python comic about programming languages"
           title="I wrote 20 short programs in Python yesterday. It was wonderful. Perl, I am leaving you.">
    </div>
    <div id="ctitle">Python</div>
    <div id="news">Check out my new book!</div>
    <ul class="comicNav">
      <li><a href="/1/">Prev</a></li>
      <li><a href="/3/">Next</a></li>
    </ul>
    <div id="transcript">
      <p>Two characters discuss programming language choices.</p>
    </div>
    <div id="wftext">
      <p>Permanent link to this comic: https://xkcd.com/353/</p>
    </div>
    <footer>
      <p>Legal, privacy, and social links.</p>
      <p>xkcd is licensed under a Creative Commons license.</p>
    </footer>
  </body>
</html>
"""


def test_xkcd_style_page_extracts_comic_title_not_chrome() -> None:
    blocks = extract_semantic_blocks(XKCD_STYLE_HTML)
    text = block_text(blocks)

    # The comic title should be extracted
    assert any("Python" in str(b) for b in blocks)

    # Nav chrome should NOT leak
    assert "comicNav" not in text
    assert "Random" not in text
    assert "Legal, privacy" not in text
    assert "Creative Commons" not in text

    # The img title/alt text should appear as content
    assert "wonderful" in text or "Python" in text


def test_low_prose_page_still_extracts_meaningful_content() -> None:
    html = b"""<!doctype html>
<html><body>
<div id="content">
  <h1>A Brief Note</h1>
  <p>One short paragraph.</p>
  <blockquote>An important quote worth reading.</blockquote>
</div>
</body></html>"""
    blocks = extract_semantic_blocks(html)
    assert len(blocks) > 0
    text = block_text(blocks)
    assert "Brief Note" in text
    assert "important quote" in text


def test_share_buttons_and_comments_stripped() -> None:
    html = b"""<!doctype html>
<html><body>
<article>
  <h1>Real Article</h1>
  <p>This is the main article content that readers care about.</p>
  <p>A second paragraph of genuine article text.</p>
  <div class="share-buttons">
    <a href="/share/twitter">Tweet</a>
    <a href="/share/facebook">Share on Facebook</a>
    <button onclick="share()">Share</button>
  </div>
  <p>Third paragraph after share buttons.</p>
</article>
<div id="comments">
  <h2>Comments</h2>
  <p>First commenter says something irrelevant.</p>
  <p>Spam comment with a promotional link.</p>
</div>
<section class="related">
  <h2>Related Articles</h2>
  <p>You might also like this other article.</p>
</section>
</body></html>"""
    blocks = extract_semantic_blocks(html)
    text = block_text(blocks)

    assert "Real Article" in text
    assert "main article content" in text
    assert "Third paragraph" in text

    # Comments should not leak
    assert "First commenter" not in text
    assert "Spam comment" not in text
    # Share buttons should not leak
    assert "Tweet" not in text
    assert "Share on Facebook" not in text
    # Related should not leak
    assert "You might also like" not in text


def test_ad_content_stripped() -> None:
    html = b"""<!doctype html>
<html><body>
<article>
  <h1>Article About Technology</h1>
  <p>A paragraph about technology trends.</p>
  <ins class="adsbygoogle" style="display:block" data-ad-client="ca-pub-123">
    Sponsored: Buy our product now!
  </ins>
  <div data-ad-slot="12345">
    Advertisement text that should be removed.
  </div>
  <p>Another paragraph of real content.</p>
</article>
</body></html>"""
    blocks = extract_semantic_blocks(html)
    text = block_text(blocks)

    assert "Article About Technology" in text
    assert "technology trends" in text
    assert "Sponsored" not in text
    assert "Advertisement text" not in text
    assert "adsbygoogle" not in text

