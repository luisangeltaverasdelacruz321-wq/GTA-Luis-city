package com.louiscity.game

import kotlin.math.*
import kotlin.random.Random

const val S = 24f
const val N = 8
const val SIZE = N * S + 8f

class Person(val x: Float, var z: Float, val dir: Float)

class World(q: Quality) {
    @Volatile var jx = 0f
    @Volatile var jy = 0f
    @Volatile var camYaw = 0f
    var dragTime = 0f
    var px = 4f
    var pz = 14f
    var ph = 0f
    var cx = 4f
    var cz = 20f
    var ch = 0f
    private var speed = 0f
    var inCar = false
    var tx = 0f
    var tz = 0f
    private var money = 0
    private var mission = 0
    private var timeLeft = 0f
    private val rnd = Random(7)
    val heights = FloatArray(N * N) { 6f + rnd.nextInt(20) }
    val people = List(q.people) { Person(rnd.nextInt(N) * S + 8.8f, rnd.nextFloat() * SIZE, if (it % 2 == 0) 1f else -1f) }
    val traffic = List(3 + q.detail * 3) { Person(rnd.nextInt(N) * S + if (it % 2 == 0) 1.6f else 6.4f, rnd.nextFloat() * SIZE, if (it % 2 == 0) 1f else -1f) }
    private val texts = listOf("Ve en carro al punto amarillo", "Entrega urgente en carro", "Bájate y recoge el sobre a pie")

    init { newMission() }

    private fun blocked(x: Float, z: Float, r: Float): Boolean {
        if (x < r || z < r || x > SIZE - r || z > SIZE - r) return true
        if (x >= N * S || z >= N * S) return false
        val a = x % S
        val b = z % S
        return a > 10f - r && a < 22f + r && b > 10f - r && b < 22f + r
    }

    fun toggleCar() {
        if (!inCar) {
            if (hypot(px - cx, pz - cz) < 5f) { inCar = true; camYaw = ch }
            return
        }
        for (side in floatArrayOf(2.2f, -2.2f)) {
            val x = cx - cos(ch) * side
            val z = cz + sin(ch) * side
            if (!blocked(x, z, 0.5f)) { px = x; pz = z; ph = ch; inCar = false; speed = 0f; return }
        }
    }

    private fun distanceToTarget() = hypot((if (inCar) cx else px) - tx, (if (inCar) cz else pz) - tz)

    private fun newMission() {
        do {
            tx = rnd.nextInt(N) * S + 4f
            tz = rnd.nextInt(N) * S + 4f
        } while (distanceToTarget() < 40f)
        timeLeft = 12f + distanceToTarget() / 7f
    }

    fun update(dt: Float) {
        dragTime -= dt
        if (inCar) {
            speed = ((speed + jy * 18f * dt) * (1f - 0.8f * dt)).coerceIn(-10f, 24f)
            ch -= jx * 2.2f * dt * (speed / 8f).coerceIn(-1f, 1f)
            val nx = cx + sin(ch) * speed * dt
            val nz = cz + cos(ch) * speed * dt
            if (blocked(nx, nz, 1.5f)) speed *= -0.3f else { cx = nx; cz = nz }
            if (dragTime <= 0f) camYaw += atan2(sin(ch - camYaw), cos(ch - camYaw)) * min(1f, 3f * dt)
        } else if (abs(jx) + abs(jy) > 0.1f) {
            val mx = sin(camYaw) * jy - cos(camYaw) * jx
            val mz = cos(camYaw) * jy + sin(camYaw) * jx
            ph = atan2(mx, mz)
            val nx = px + mx * 7f * dt
            val nz = pz + mz * 7f * dt
            if (!blocked(nx, pz, 0.5f)) px = nx
            if (!blocked(px, nz, 0.5f)) pz = nz
        }
        for (p in people) p.z = (p.z + p.dir * 2f * dt + SIZE) % SIZE
        for (t in traffic) {
            val gap = ((if (inCar) cz else pz) - t.z) * t.dir
            if (!(abs((if (inCar) cx else px) - t.x) < 2.6f && gap > 0f && gap < 7f)) t.z = (t.z + t.dir * 9f * dt + SIZE) % SIZE
        }
        val rightMode = if (mission % 3 == 2) !inCar else inCar
        if (rightMode && distanceToTarget() < 3.5f) { money += 100; mission++; newMission() }
        else if (mission % 3 == 1) { timeLeft -= dt; if (timeLeft <= 0f) newMission() }
    }

    fun status(): String {
        val t = if (mission % 3 == 1) " (${timeLeft.toInt()} s)" else ""
        return "$ $money  |  ${texts[mission % 3]}$t  |  ${distanceToTarget().toInt()} m"
    }
}
