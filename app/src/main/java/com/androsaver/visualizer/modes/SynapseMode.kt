package com.androsaver.visualizer.modes

import com.androsaver.visualizer.AudioData
import com.androsaver.visualizer.GLDraw
import kotlin.math.*

/**
 * psysuals living graph: gradual parent-linked births and oldest-node retirement;
 * surviving edge signals are remapped rather than discarded.
 *
 * The network breathes with the music (psysuals 3.28). Its size follows the
 * energy of the track: busy passages sprout new dots from recently fired nodes
 * (up to 150 points), each arriving with a flash and a small ring at its parent,
 * and calmer passages shrink it again, down to a sparse 48 points in silence. Firing
 * nodes send out rings, arriving signals burst into sparks, signals shift
 * colour along their path, and strong beats add red/blue RGB-split fringes.
 */
class SynapseMode : BaseMode() {

    override val name = "Synapse"

    internal companion object {
        const val INITIAL_NODES = 55
        const val MIN_NODES = 28
        const val MAX_NODES = 150
        /** Network size without music; activity grows it beyond this, quiet shrinks it back. */
        const val QUIET_NODES = 48
        /** Growth drive below this (motion units, 0..1.5) counts as quiet. */
        const val GROWTH_FLOOR = .12f
        /** Drive above the floor at which the network aims for its full size. */
        const val GROWTH_SPAN = .55f
        const val GROWTH_RATE = .11f      // sprouts per second per missing node (0.6..6 per second)
        const val SHRINK_MARGIN = 3       // nodes above the target before the network shrinks
        const val EDGES_PER_NODE = 3
        const val MAX_SIGNALS = 240
        const val MAX_RINGS = 60
        const val MAX_SPARKS = 400
        const val SPARKS_PER_ARRIVAL = 4
        const val BURSTS_PER_FRAME = 3
        private const val RING_FLOATS = 6   // x, y, radius, max radius, hue, life
        private const val SPARK_FLOATS = 6  // x, y, vx, vy, hue, life
        val TAU = (2.0 * PI).toFloat()
    }

    private data class Signal(val edgeIdx: Int, var t: Float, val spd: Float, val hue: Float)

    private val nodeX = ArrayList<Float>(MAX_NODES)
    private val nodeY = ArrayList<Float>(MAX_NODES)
    private val anchorX = ArrayList<Float>(MAX_NODES)
    private val anchorY = ArrayList<Float>(MAX_NODES)
    private val wanderPhase = ArrayList<Float>(MAX_NODES)
    private val wanderSpeed = ArrayList<Float>(MAX_NODES)
    private val wanderAmp = ArrayList<Float>(MAX_NODES)
    private val edges = ArrayList<IntArray>(MAX_NODES * EDGES_PER_NODE)
    private val outgoing = ArrayList<ArrayList<Int>>(MAX_NODES)
    private val glow = ArrayList<Float>(MAX_NODES)
    private val signals = ArrayList<Signal>(MAX_SIGNALS)

    private val visibility=ArrayList<Float>(MAX_NODES)
    private val originX=ArrayList<Float>(MAX_NODES);private val originY=ArrayList<Float>(MAX_NODES)
    private val rings = FloatArray(MAX_RINGS * RING_FLOATS)
    private val sparks = FloatArray(MAX_SPARKS * SPARK_FLOATS)
    private val colour = FloatArray(4)
    private val nearestIdx = IntArray(EDGES_PER_NODE)
    private val nearestDist = FloatArray(EDGES_PER_NODE)
    private var retiring=false
    internal var nNodes = INITIAL_NODES
        private set
    internal var ringCount = 0
        private set
    internal var sparkCount = 0
        private set
    internal var energy = 0f
        private set
    internal var split = 0f
        private set
    private var growth = 0f
    /** Size the network currently aims for. */
    internal var targetNodes = QUIET_NODES.toFloat()
        private set
    private var hue = 0f
    private var beatPrev = 0f
    private var autoFireCd = 30f
    private var topologyCd = 120f
    private var initialized = false
    private var lastW = 0f
    private var lastH = 0f

    internal val edgeCount: Int get() = edges.size
    internal fun signalEdgesValid(): Boolean = signals.all { it.edgeIdx in edges.indices }

    override fun reset() {
        nNodes = INITIAL_NODES
        visibility.clear();originX.clear();originY.clear();retiring=false
        nodeX.clear()
        nodeY.clear()
        anchorX.clear()
        anchorY.clear()
        wanderPhase.clear()
        wanderSpeed.clear()
        wanderAmp.clear()
        edges.clear()
        outgoing.clear()
        glow.clear()
        signals.clear()
        ringCount = 0; sparkCount = 0
        energy = 0f; growth = 0f; split = 0f; targetNodes = QUIET_NODES.toFloat()
        hue = 0f
        beatPrev = 0f
        autoFireCd = 30f
        topologyCd = 120f
        initialized = false
        lastW = 0f
        lastH = 0f
    }

    private fun randomNode(W: Float, H: Float): Pair<Float, Float> {
        val ang = Math.random().toFloat() * TAU
        val r = (0.10f + Math.random().toFloat() * 0.34f) * minOf(W, H)
        val x = W / 2f + cos(ang) * r * (0.80f + Math.random().toFloat() * 0.40f)
        val y = H / 2f + sin(ang) * r * (0.60f + Math.random().toFloat() * 0.30f)
        return x to y
    }

    private fun addNode(W: Float, H: Float) {
        val parent=if(initialized && nodeX.isNotEmpty()) {
            val candidates=nodeX.indices.filter{visibility[it]>=.9f}.ifEmpty{nodeX.indices.toList()}
            var credit=Math.random().toFloat()*candidates.sumOf{(.1f+glow[it]).toDouble()}.toFloat()
            candidates.firstOrNull{credit-=.1f+glow[it];credit<=0f}?:candidates.last()
        } else -1
        val origin=if(parent>=0) nodeX[parent] to nodeY[parent] else randomNode(W,H)
        val a=atan2(origin.second-H*.5f,origin.first-W*.5f)+(Math.random().toFloat()*2.4f-1.2f)
        val distance=(.05f+Math.random().toFloat()*.06f)*minOf(W,H)
        var x=origin.first; var y=origin.second
        if(parent>=0) {
            x=origin.first+cos(a)*distance; y=origin.second+sin(a)*distance
            if(x !in W*.06f..W*.94f || y !in H*.06f..H*.94f) {
                // Branch back inward instead of piling sprouts on the border.
                x=origin.first-cos(a)*distance; y=origin.second-sin(a)*distance
            }
            x=x.coerceIn(W*.06f,W*.94f); y=y.coerceIn(H*.06f,H*.94f)
        }
        visibility.add(if(parent>=0)0f else 1f);originX.add(origin.first);originY.add(origin.second)
        nodeX.add(x)
        nodeY.add(y)
        anchorX.add(x)
        anchorY.add(y)
        wanderPhase.add(Math.random().toFloat() * TAU)
        wanderSpeed.add(0.006f + Math.random().toFloat() * 0.012f)
        wanderAmp.add((0.012f + Math.random().toFloat() * 0.033f) * minOf(W, H))
        // A new dot arrives with a flash and a small ring at its parent.
        glow.add(if (parent >= 0) 1f else 0f)
        outgoing.add(ArrayList())
        nNodes = nodeX.size
        if (parent >= 0) {
            glow[parent] = 1f
            ring(parent, .035f, (hue + parent.toFloat() / nNodes * .4f) % 1f)
        }
    }

    private fun rebuildEdges(removed:Int?=null) {
        val active=signals.mapNotNull{signal -> edges.getOrNull(signal.edgeIdx)?.let{edge ->
            if(removed!=null && (edge[0]==removed || edge[1]==removed))null else {
                val a=edge[0]-if(removed!=null&&edge[0]>removed)1 else 0
                val b=edge[1]-if(removed!=null&&edge[1]>removed)1 else 0
                Triple(a,b,signal)
            }
        }}
        edges.clear()
        outgoing.clear()
        repeat(nNodes) { outgoing.add(ArrayList()) }

        // Allocation-free top-3 scan; the graph rewires on every sprout and
        // reaches 150 nodes, where sorting a boxed list per node was wasteful.
        // Ties keep the lower index first, as a stable sort would.
        val k = minOf(EDGES_PER_NODE, nNodes - 1)
        for (i in 0 until if (k > 0) nNodes else 0) {
            var found = 0
            val xi = nodeX[i]; val yi = nodeY[i]
            for (j in 0 until nNodes) {
                if (j == i) continue
                val d = hypot(nodeX[j] - xi, nodeY[j] - yi)
                if (found == k && d >= nearestDist[k - 1]) continue
                var p = if (found < k) found++ else k - 1
                while (p > 0 && nearestDist[p - 1] > d) {
                    nearestDist[p] = nearestDist[p - 1]; nearestIdx[p] = nearestIdx[p - 1]; p--
                }
                nearestDist[p] = d; nearestIdx[p] = j
            }
            for (n in 0 until found) edges.add(intArrayOf(i, nearestIdx[n]))
        }
        for ((edgeIndex, edge) in edges.withIndex()) {
            outgoing[edge[0]].add(edgeIndex)
        }

        val lookup=edges.withIndex().associate{(i,edge)-> (edge[0] to edge[1]) to i}
        signals.clear()
        for((a,b,signal) in active) lookup[a to b]?.let{signals.add(signal.copy(edgeIdx=it))}
    }

    private fun init(W: Float, H: Float) {
        visibility.clear();originX.clear();originY.clear();retiring=false
        nodeX.clear()
        nodeY.clear()
        anchorX.clear()
        anchorY.clear()
        wanderPhase.clear()
        wanderSpeed.clear()
        wanderAmp.clear()
        glow.clear()
        outgoing.clear()
        repeat(nNodes) { addNode(W, H) }
        rebuildEdges()
        lastW = W
        lastH = H
        initialized = true
    }

    private fun mutateTopology(W: Float, H: Float, add: Boolean) {
        when {
            add && nNodes < MAX_NODES -> addNode(W, H)
            !add && nNodes > MIN_NODES -> {
                val idx = 0
                visibility.removeAt(idx);originX.removeAt(idx);originY.removeAt(idx)
                nodeX.removeAt(idx)
                nodeY.removeAt(idx)
                anchorX.removeAt(idx)
                anchorY.removeAt(idx)
                wanderPhase.removeAt(idx)
                wanderSpeed.removeAt(idx)
                wanderAmp.removeAt(idx)
                glow.removeAt(idx)
                nNodes = nodeX.size
            }
            else -> return
        }
        rebuildEdges(if(add)null else 0)
    }

    private fun ring(idx: Int, size: Float, h: Float) {
        if (ringCount == MAX_RINGS) {
            System.arraycopy(rings, RING_FLOATS, rings, 0, (MAX_RINGS - 1) * RING_FLOATS)
            ringCount--
        }
        val o = ringCount++ * RING_FLOATS
        rings[o] = nodeX[idx]; rings[o + 1] = nodeY[idx]; rings[o + 2] = 0f
        rings[o + 3] = size * minOf(lastW, lastH); rings[o + 4] = h; rings[o + 5] = 1f
    }

    /** Sparks fly outward where a signal arrives. */
    private fun burst(x: Float, y: Float, h: Float, speedScale: Float) {
        if (sparkCount + SPARKS_PER_ARRIVAL > MAX_SPARKS) {
            val drop = sparkCount + SPARKS_PER_ARRIVAL - MAX_SPARKS
            System.arraycopy(sparks, drop * SPARK_FLOATS, sparks, 0, (sparkCount - drop) * SPARK_FLOATS)
            sparkCount -= drop
        }
        repeat(SPARKS_PER_ARRIVAL) {
            val angle = Math.random().toFloat() * TAU
            val speed = (.6f + Math.random().toFloat() * 1.2f) * speedScale
            val o = sparkCount++ * SPARK_FLOATS
            sparks[o] = x; sparks[o + 1] = y
            sparks[o + 2] = cos(angle) * speed; sparks[o + 3] = sin(angle) * speed
            sparks[o + 4] = ((h + .25f + (Math.random().toFloat() - .5f) * .1f) % 1f + 1f) % 1f
            sparks[o + 5] = .7f + Math.random().toFloat() * .3f
        }
    }

    private fun fire(idx: Int, fanout: Int = 2, ringSize: Float = 0f) {
        if (idx !in 0 until nNodes || visibility[idx]<.9f || (idx==0 && retiring)) return
        glow[idx] = 1f
        val h = (hue + idx.toFloat() / nNodes.coerceAtLeast(1) * 0.4f) % 1f
        if (ringSize > 0f) ring(idx, ringSize, h)
        val outList = outgoing.getOrNull(idx) ?: return
        if (outList.isEmpty() || signals.size >= MAX_SIGNALS) return
        val count = fanout.coerceIn(1, outList.size)
        for (edgeIndex in outList.shuffled().take(count)) {
            if (signals.size >= MAX_SIGNALS) break
            signals.add(Signal(edgeIndex, 0f, 0.020f + Math.random().toFloat() * 0.010f, h))
        }
    }

    override fun draw(draw: GLDraw, audio: AudioData, tick: Int) {
        val W = draw.W.coerceAtLeast(1).toFloat()
        val H = draw.H.coerceAtLeast(1).toFloat()
        val response=prepare(draw,audio);val step=response.step
        val bass=response.motion[0];val mid=response.motion[1];val high=response.motion[2]
        if(!initialized) init(W,H) else if(W!=lastW || H!=lastH) {
            val sx=W/lastW;val sy=H/lastH
            for(i in nodeX.indices){nodeX[i]*=sx;nodeY[i]*=sy;anchorX[i]*=sx;anchorY[i]*=sy;originX[i]*=sx;originY[i]*=sy;wanderAmp[i]*=minOf(sx,sy)}
            lastW=W;lastH=H
            // Rings and sparks are short-lived; drop them instead of rescaling.
            ringCount=0;sparkCount=0
        }
        val span = minOf(W, H)

        hue=(hue+(.003f+mid*.002f)*step)%1f
        // The network size aims at a target that follows the music.
        val growthDrive = maxOf(0f, energy - GROWTH_FLOOR) / GROWTH_SPAN
        val target = QUIET_NODES + (MAX_NODES - QUIET_NODES) * minOf(1f, growthDrive)
        val shrinking = nNodes > target + SHRINK_MARGIN
        targetNodes = target

        // Fade the oldest node out before retiring it. While the network is
        // larger than the music calls for, nodes fade and retire quickly.
        val retireTime = if (shrinking) 22f else 60f
        for(i in nodeX.indices) visibility[i]=(visibility[i]+if(i==0&&retiring)-step/retireTime else step/75f).coerceIn(0f,1f)
        if(retiring && visibility[0]<=1e-8f) {
            mutateTopology(W,H,false);retiring=false
            // Ordinary turnover replaces the retired node; a shrinking network does not.
            if(!shrinking) mutateTopology(W,H,true)
        }
        topologyCd-=step
        if(topologyCd<=0f && !retiring){retiring=true;topologyCd=if(shrinking)8f else 180f}

        val minX = minOf(4f, W / 2f)
        val maxX = maxOf(minX, W - minX)
        val minY = minOf(4f, H / 2f)
        val maxY = maxOf(minY, H - minY)
        for (i in 0 until nNodes) {
            wanderPhase[i] += wanderSpeed[i] * (1f + high * .25f + bass * .1f)*step*response.motionScale
            val phase = wanderPhase[i]
            nodeX[i] = (anchorX[i] + sin(phase) * wanderAmp[i]).coerceIn(minX, maxX)
            nodeY[i] = (anchorY[i] + cos(phase * 0.77f) * wanderAmp[i] * 0.72f)
                .coerceIn(minY, maxY)
            if(visibility[i]<1f && !(i==0 && retiring)){
                val t=visibility[i];val ease=t*t*(3f-2f*t)
                nodeX[i]=originX[i]+(nodeX[i]-originX[i])*ease;nodeY[i]=originY[i]+(nodeY[i]-originY[i])*ease
            }
        }

        if (audio.beat > 0.65f && beatPrev <= 0.65f) {
            repeat((1 + bass * 3).toInt()) {
                val idx = (Math.random() * nNodes).toInt().coerceIn(0, nNodes - 1)
                fire(idx, fanout = 2 + (high * 2f).toInt(), ringSize = .12f + .08f * minOf(1f, audio.beat / 1.5f))
            }
            split = maxOf(split, minOf(1f, audio.beat * .6f) * response.accent)
        }
        beatPrev = audio.beat
        split *= .88f.pow(step)

        autoFireCd-=step
        if (autoFireCd <= 0) {
            val idx = (Math.random() * nNodes).toInt().coerceIn(0, nNodes - 1)
            fire(idx, fanout = 1)
            autoFireCd = maxOf(8f,25f-mid*15f)
        }

        val spdMul = 1f + bass * 2f
        val liveSignals = ArrayList<Signal>(signals.size)
        val firedNodes = ArrayList<Int>()
        for (signal in signals) {
            val edge = edges.getOrNull(signal.edgeIdx) ?: continue
            signal.t += signal.spd * spdMul*step
            if (signal.t < 1f) liveSignals.add(signal) else firedNodes.add(edge[1])
        }
        signals.clear()
        signals.addAll(liveSignals)
        for ((n, idx) in firedNodes.take(18).withIndex()) {
            if (n < BURSTS_PER_FRAME && idx in 0 until nNodes) {
                burst(nodeX[idx], nodeY[idx], (hue + idx.toFloat() / nNodes * .4f) % 1f, span * .0016f * (1f + bass))
            }
            fire(idx, fanout = 1 + (mid * 2f).toInt(), ringSize = if (Math.random() < .08) .05f else 0f)
        }

        // Music grows the graph: sprouts appear on recently fired nodes, the
        // faster the further the network is below its target size.
        val drive = minOf(1.5f, .5f * (bass + mid) + firedNodes.size * .015f)
        energy += (drive - energy) * (1f - .97f.pow(step))
        val missing = target - nNodes
        if (missing >= 1f && nNodes < MAX_NODES) {
            growth += (missing * GROWTH_RATE).coerceIn(.6f, 6f) * step / 60f
            if (growth >= 1f) { growth -= 1f; mutateTopology(W, H, true) }
        } else growth = 0f

        // Rings expand and fade; sparks drift outward and fade.
        var kept = 0
        for (r in 0 until ringCount) {
            val o = r * RING_FLOATS
            val life = rings[o + 5] - step / 45f
            if (life <= 0f) continue
            val d = kept++ * RING_FLOATS
            if (d != o) System.arraycopy(rings, o, rings, d, RING_FLOATS)
            rings[d + 5] = life
            rings[d + 2] = rings[d + 3] * (1f - life * life)
        }
        ringCount = kept
        kept = 0
        val drag = .94f.pow(step)
        for (p in 0 until sparkCount) {
            val o = p * SPARK_FLOATS
            val life = sparks[o + 5] - step / 32f
            if (life <= 0f) continue
            val d = kept++ * SPARK_FLOATS
            if (d != o) System.arraycopy(sparks, o, sparks, d, SPARK_FLOATS)
            sparks[d] += sparks[d + 2] * step; sparks[d + 1] += sparks[d + 3] * step
            sparks[d + 2] *= drag; sparks[d + 3] *= drag
            sparks[d + 5] = life
        }
        sparkCount = kept

        for (i in 0 until nNodes) glow[i] = maxOf(0f, glow[i] - 0.035f*step)

        draw.fadeBlackTimed(18f / 255f,step)

        for (edge in edges) {
            val from = edge[0]
            val h = (hue + from.toFloat() / nNodes * 0.3f) % 1f
            val vis=minOf(visibility[from],visibility[edge[1]])
            val c = GLDraw.hsl(h, l = (0.06f + glow[from] * 0.14f)*vis)
            draw.line(nodeX[from], nodeY[from], nodeX[from]+(nodeX[edge[1]]-nodeX[from])*vis, nodeY[from]+(nodeY[edge[1]]-nodeY[from])*vis,
                c[0], c[1], c[2], c[3])
        }

        draw.setAdditiveBlend()
        // Growing branches: a bright tendril from the parent to each sprout.
        for (i in 0 until nNodes) {
            val vis = visibility[i]
            if (vis >= 1f || (i == 0 && retiring)) continue
            GLDraw.hsl((hue + i.toFloat() / nNodes * .4f) % 1f, .9f, .15f + .45f * (1f - vis), 1f, colour)
            draw.antiAliasedLine(originX[i], originY[i], nodeX[i], nodeY[i], colour[0], colour[1], colour[2], 1f, 2f)
        }

        // Rings from firing nodes, with RGB fringes during a beat split.
        val offset = split * span * .007f
        for (r in 0 until ringCount) {
            val o = r * RING_FLOATS
            val x = rings[o]; val y = rings[o + 1]; val radius = rings[o + 2]; val life = rings[o + 5]
            if (radius < 2f) continue
            if (offset > .5f) {
                draw.circle(x - offset, y, radius, .63f * life, 0f, .16f * life, 1f, filled = false, segments = 40)
                draw.circle(x + offset, y, radius, 0f, .2f * life, .67f * life, 1f, filled = false, segments = 40)
            }
            GLDraw.hsl(rings[o + 4], 1f, .40f * life, 1f, colour)
            draw.circle(x, y, radius, colour[0], colour[1], colour[2], 1f, filled = false, segments = 40)
        }

        // Sparks
        val sparkRadius = maxOf(1f, span / 720f)
        for (p in 0 until sparkCount) {
            val o = p * SPARK_FLOATS
            GLDraw.hsl(sparks[o + 4], 1f, .65f * sparks[o + 5], 1f, colour)
            draw.particle(sparks[o], sparks[o + 1], sparkRadius, colour[0], colour[1], colour[2], 1f)
        }

        for (signal in signals) {
            val edge = edges.getOrNull(signal.edgeIdx) ?: continue
            val sx = nodeX[edge[0]] + (nodeX[edge[1]] - nodeX[edge[0]]) * signal.t
            val sy = nodeY[edge[0]] + (nodeY[edge[1]] - nodeY[edge[0]]) * signal.t
            val h = (signal.hue + signal.t * .3f) % 1f   // colour shifts as the signal travels
            val bright = minOf(.95f,.55f+response.light[0]*.2f*response.accent+response.light[2]*.1f)*minOf(visibility[edge[0]],visibility[edge[1]])
            val radius = maxOf(2f, 3f + bass * 2f)
            if (offset > .5f) {
                draw.circle(sx - offset, sy, radius, .9f * bright, 0f, .24f * bright, 1f, filled = true, segments = 8)
                draw.circle(sx + offset, sy, radius, 0f, .31f * bright, .94f * bright, 1f, filled = true, segments = 8)
            }
            val glowColor = GLDraw.hsl(h, l = bright * 0.30f)
            draw.circle(sx, sy, radius + 3f, glowColor[0], glowColor[1], glowColor[2],
                glowColor[3], filled = true, segments = 8)
            val color = GLDraw.hsl(h, l = bright)
            draw.circle(sx, sy, radius, color[0], color[1], color[2], color[3],
                filled = true, segments = 8)
        }

        for (i in 0 until nNodes) {
            val g = glow[i]*visibility[i]
            val h = (hue + i.toFloat() / nNodes * 0.4f) % 1f
            if (g > 0.05f) {
                val radius = maxOf(2f, 4f + g * 8f + bass * 4f)
                if (offset > .5f) {
                    draw.circle(nodeX[i] - offset, nodeY[i], radius, .86f * g, 0f, .24f * g, 1f, filled = true, segments = 8)
                    draw.circle(nodeX[i] + offset, nodeY[i], radius, 0f, .31f * g, .9f * g, 1f, filled = true, segments = 8)
                }
                val glowColor = GLDraw.hsl(h, l = g * 0.22f)
                draw.circle(nodeX[i], nodeY[i], radius + 3f, glowColor[0], glowColor[1],
                    glowColor[2], glowColor[3], filled = true, segments = 8)
                val color = GLDraw.hsl(h, l = g * 0.70f)
                draw.circle(nodeX[i], nodeY[i], radius, color[0], color[1], color[2],
                    color[3], filled = true, segments = 8)
            } else {
                val color = GLDraw.hsl(h, l = 0.10f*visibility[i])
                draw.circle(nodeX[i], nodeY[i], 2f, color[0], color[1], color[2],
                    color[3], filled = true, segments = 6)
            }
        }
        draw.setNormalBlend()
    }
}
