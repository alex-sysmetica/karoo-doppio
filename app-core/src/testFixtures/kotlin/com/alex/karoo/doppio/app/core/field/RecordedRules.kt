package com.alex.karoo.doppio.app.core.field

import com.alex.karoo.doppio.app.core.math.JsMath

/**
 * The Secondary size rules the field fixtures were recorded with, its six sizes as steps 0 … 5
 * for sizes 1 … 6: the second value in fifths from the name's capitals to half the native main,
 * the main 6 % of its size down a step, Baseline's second value at half the main at every size,
 * Header's second value 2 px after its icon, marks that keep the clears as their shapes do, so a
 * mark moves its icon in Header ([marksKeepClears]), and no least drop of Header's second icon
 * ([secondIconDrop]), icon rows that move apart half each ([mainIconsStay]) and as far as
 * their marks need ([marksMoveRows]), and a zone chip's icon centred on the chip
 * ([chipIconOnRow]). The recorded cases run on them until the field fixtures get another
 * source than the frozen mock; the rider's rules are [SecondaryRules.CURRENT].
 */
object RecordedRules : SecondaryRules {
    private val MAIN = listOf(1.0, 0.94, 0.88, 0.82, 0.76, 0.70)
    private const val HALF = 0.5
    private const val ICON_GAP = 2

    /** The step of a recorded size 1 … 6. */
    fun step(size: Int): Int {
        require(size in 1..MAIN.size) { "no recorded size $size" }
        return size - 1
    }

    override fun second(step: Int, s0: Int, sMax: Int): Int =
        JsMath.round(s0 + ((sMax - s0) * step) / (MAIN.size - 1).toDouble())

    override fun mainShare(step: Int): Double = MAIN[step]

    override val leastShare: Double = MAIN.last()

    override fun baselineShare(step: Int, s0: Int, sMax: Int, n: Int): Double = HALF

    override fun iconGap(tokens: FieldTokens): Int = ICON_GAP

    override fun baselineGap(main: Int, tokens: FieldTokens): Double =
        maxOf(tokens.proposal.gapMin.toDouble(), tokens.proposal.gapRatio * main)

    override val iconPairGap: Double = 0.0

    override val baselineIconsByShape: Boolean = false

    override val baselineInkAtInset: Boolean = false

    override val headerInkAtInset: Boolean = false

    override val marksKeepClears: Boolean = true

    override val secondIconDrop: Double = 0.0

    override val mainIconsStay: Boolean = false

    override val marksMoveRows: Boolean = true

    override val chipIconOnRow: Boolean = false

    override val oneMainSize: Boolean = false

    override val linesAlike: Boolean = false

    override val secondIconPlace: SecondIconPlace = SecondIconPlace.RULES
}
