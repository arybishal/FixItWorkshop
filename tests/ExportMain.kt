package com.arybishal.fixitworkshop
fun main() {
    for (l in Levels.all) {
        println("LEVEL ${l.number} ${l.objectName}")
        for (p in l.parts) println("PART ${p.id} ${p.name.replace(' ','_')} ${p.x} ${p.y} ${p.z} ${p.w} ${p.h} ${p.d} ${p.rotZ} ${p.wornRgb} ${p.restoredRgb} ${p.core} ${p.shape}")
        for (s in l.screws) { val pos = l.screwPos(s); println("SCREW ${s.id} ${s.partId} ${pos[0]} ${pos[1]} ${pos[2]} ${s.color}") }
        println("QUEUE ${l.boxQueue.joinToString(",")}")
    }
}
