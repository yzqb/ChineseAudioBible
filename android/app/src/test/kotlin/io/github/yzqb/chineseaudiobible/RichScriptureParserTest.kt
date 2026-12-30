package io.github.yzqb.chineseaudiobible.ui.reader

import org.junit.Assert.assertEquals
import org.junit.Test

class RichScriptureParserTest {

    @Test
    fun parseSegments_unwrapsAddedWordsAndPreservesNestedProperNames() {
        val rich = "他就成了有灵的活人，[[名叫{{亚当}}]]。有一日生了{{该隐}}[f:0]。<<（细拉）>>"
        val segs = RichScriptureParser.parseSegments(rich)

        assertEquals(RichSegmentType.PLAIN, segs[0].type)
        assertEquals("他就成了有灵的活人，名叫", segs[0].text)
        assertEquals(RichSegmentType.PROPER_NAME, segs[1].type)
        assertEquals("亚当", segs[1].text)
        assertEquals(RichSegmentType.PROPER_NAME, segs[3].type)
        assertEquals("该隐", segs[3].text)
        assertEquals(RichSegmentType.FOOTNOTE_REF, segs[4].type)
        assertEquals(0, segs[4].footnoteIndex)
        assertEquals(RichSegmentType.SELAH, segs[6].type)
        assertEquals("（细拉）", segs[6].text)
    }

    @Test
    fun parseSegments_preservesPoetryNewlines() {
        val rich = "耶和华是我的牧者，\n我必不致缺乏。"
        val segs = RichScriptureParser.parseSegments(rich)
        assertEquals(1, segs.size)
        assertEquals(rich, segs[0].text)
    }
}
