package com.aitrainer.game

import kotlin.math.*

/** The same character recipe produces a detailed display model and a smaller field LOD.
 * Joint 0 = root, 1 = torso, 2 = head, 3/4 = hair, 5/6 = sleeves, 7/8 = forearms,
 * 9/10 = legs, 11/12 = shins. Every side is closed so the gallery can rotate freely. */
internal object Figurines {
    const val INK=0x302744
    const val IVORY=0xFFF3DD
    const val GOLD=0xFFC765
    const val SKIN=0xFFDBBF
    fun mix(a: Int,b: Int,t: Int): Int {
        fun part(i: Int) = (((a shr i and 255)*(10-t)+(b shr i and 255)*t)/10) shl i
        return part(16) or part(8) or part(0)
    }
    fun build(id: String,l: BattleRig.Look,small: Boolean) = StudioMesh(if(small) 7 else 14).apply {
        val h=l.hair
        val a=l.trim
        val d=l.dress
        val dark=mix(h,INK,3)
        val trim=mix(d,INK,4)
        val trainer=id=="trainer" || id=="rival"
        val suit=trainer || id in listOf("nemotron","mimo","ascend","cursor","longcat","ollama","comfyui")
        val gown=id in listOf("ernie","hunyuan","ling","rwkv","stability","mistral","moss")
        val res=if(small) 10 else 24
        val o=l.ornament
        fun gem(x: Float,y: Float,z: Float,r: Float,c: Int) {
            rod(x,y,z,x,y+r*1.3f,z,r,0f,c,5)
            rod(x,y,z,x,y-r*1.3f,z,r,0f,c,5)
        }
        joint=1
        ball(0f,45f,0f,11.6f,14f,8.3f,d)
        ball(0f,56f,0f,6f,6f,6f,SKIN)
        if(!suit) {
            val hem=if(gown) 8f else 25f
            skirt(hem,39-hem,19f,9.5f,d)
            skirt(hem-1f,2.5f,19.25f,18.6f,a)
            ball(0f,hem+.35f,0f,18.9f,1.7f,15f,trim)
            if(!small) skirt(hem+3f,1f,if(gown)18f else 17f,if(gown)17.8f else 16.5f,GOLD)
        } else {
            ball(0f,33f,0f,11.5f,7f,8f,INK)
            ball(0f,41f,0f,12f,10f,9f,d)
            ball(0f,44f,-8f,11f,13f,5f,trim)
            box(0f,43f,-12f,6f,5f,1f,a)
            box(0f,44f,8.65f,.52f,8f,.6f,IVORY)
        }
        ball(0f,37.5f,0f,11.7f,2.3f,8.85f,trim)
        ball(0f,52f,0f,12f,3.8f,9.5f,IVORY)
        for(k in 0..1) {
            val u=2f*k-1
            joint=1
            ball(u*4.4f,50f,9.4f,5.5f,3f,2f,a,detail,u*.48f)
            rod(u*2,50f,9f,u*5,42f,9f,1.7f,1.1f,a)
            if(!small) for(j in 0..2) ball(u*3,39.8f+j*3,8.4f,1f,1f,1f,GOLD,8)
            joint=9+k
            val socks=if (suit) INK else if(l.style==2) IVORY else trim
            rod(u*6,33f,0f,u*7,17f,0f,5.6f,4f,if(suit) INK else SKIN)
            ball(u*7,17f,0f,4.1f,4.1f,4.1f,socks)
            joint=11+k
            rod(u*7,18f,0f,u*7,6f,0f,4.5f,3.6f,socks)
            rod(u*7,16f,0f,u*7,17.5f,0f,4.62f,4.62f,a)
            ball(u*7,5f,2f,5.5f,5.1f,7.7f,trim)
            ball(u*7,2f,2f,5.75f,1.65f,7.9f,INK)
            ball(u*7,7f,6f,4.6f,1.2f,2.3f,a)
            joint=5+k
            ball(u*11,49.5f,0f,5.65f,6.35f,5.6f,d)
            rod(u*11,50f,0f,u*14,39f,1f,4.75f,3.95f,d)
            joint=7+k
            ball(u*14,39f,1f,4.3f,4.35f,4.2f,d)
            rod(u*14,39f,1f,u*16,31f,4f,4.2f,if(gown) 7f else 4.4f,d)
            ball(u*16,31f,4f,if(gown)7.15f else 4.9f,2.7f,5.35f,a)
            ball(u*16.4f,28.1f,5f,3.95f,4.45f,4f,SKIN)
            ball(u*14.1f,28.8f,7f,1.85f,2.25f,2f,SKIN)
        }
        joint=1
        finish=2
        gem(0f,49f,11f,2.8f,GOLD)
        gem(0f,49f,12f,1.7f,a)
        gem(0f,37.5f,9f,1.85f,GOLD)
        finish=1
        joint=2
        ball(0f,77f,4f,24.8f,22.3f,21.6f,SKIN,if(small) 14 else 36)
        finish=3
        ball(0f,82f,-4f,28.5f,25.8f,24.8f,h,res)
        ball(0f,94.3f,1f,26.8f,14.3f,22f,h,res)
        val bias=when(o) { "flower","hat","moon" -> 1f; "cat","horn","crown" -> 0f; else -> -1f }
        for(i in -3..3) {
            val r=abs(i).toFloat()
            val tilt=if(bias==0f) i*.14f else bias*.34f+i*.063f
            val length=if(i==0) 10.3f else 8.6f+r*.66f
            ball(i*6.5f,95.8f-r*.73f,19f-r*r*.48f,5.2f,length,5f,
                if(i%2==0) h else mix(h,IVORY,1),detail,tilt)
        }
        for(k in 0..1) {
            val u=k*2f-1f
            joint=2
            ball(u*23,78f,10f,4.7f,6f,4f,SKIN)
            ball(u*23.25f,80.6f,13.8f,4.4f,16.2f,5.3f,h,detail,u*.104f)
            if(!small) {
                ball(u*25,72f,10f,2.7f,3f,3f,GOLD,10)
                gem(u*25,66f,11f,2.7f,a)
            }
            joint=3+k
            when(l.style) {
                0 -> {
                    ball(u*22,73f,-2f,7.9f,17f,15f,h,detail,-u*.14f)
                    ball(u*10,69f,-10f,14f,16f,13f,dark)
                }
                1 -> {
                    ball(u*12,59f,-14f,15f,33f,9f,dark,detail,u*.12f)
                    for(j in 0..2) {
                        ball(u*(14f+5.2f*j),58f+j*3,-19f+j*6.9f,6.4f,32f-j*2.6f,7.4f,
                            if(j==1) h else mix(h,INK,1),detail,u*(.16f+j*.043f))
                        ball(u*(21f+5*j),33f+j*3,-19f+j*6.9f,4f,10f,5f,h,detail,-u*.43f)
                    }
                }
                else -> {
                    ball(u*27,86f,-4f,9f,9.3f,9f,a)
                    ball(u*32,71f,-6f,10.5f,19f,10f,h,detail,u*.21f)
                    ball(u*35,54f,-6f,9f,13f,9f,mix(h,a,2),detail,-u*.42f)
                    ball(u*31,43f,-6f,5.5f,8f,6.5f,dark,detail,u*.4f)
                }
            }
            joint=2
            finish=2
            when(o) {
                "cat","ears" -> {
                    val ear=if(o=="cat") 10.4f else 6f
                    rod(u*19,95f,0f,u*26,112f,1f,ear,.55f,h)
                    rod(u*19,96f,5f,u*25,109f,3f,ear*.62f,.4f,0xFF98AE)
                }
                "phones" -> {
                    ball(u*27.1f,79f,4f,6.85f,10f,10.1f,INK)
                    ball(u*28.6f,79f,4f,6.6f,8.15f,8.25f,a)
                    ball(u*31.8f,79f,5f,4f,5.3f,5f,0x8EF6FF)
                    if(k==0) {
                        rod(-30f,75f,9f,-17f,67f,24f,1f,1f,INK)
                        ball(-16f,67f,24f,3f,2f,2f,INK)
                    }
                }
                "horn" -> {
                    rod(u*21,95f,0f,u*29,103f,-2f,6f,3.65f,IVORY)
                    ball(u*29,103f,-2f,3.65f,3.65f,3.65f,IVORY)
                    rod(u*29,103f,-2f,u*26,114f,-5f,3.7f,0f,IVORY)
                    ball(u*22,97f,0f,6.35f,5.6f,6.15f,GOLD)
                }
                "lace" -> for(j in 0..4) ball(u*j*5,104.5f-j*j*.65f,8f,5f,5f,4f,IVORY)
                "crown" -> gem(u*9,104f,11f,5f,GOLD)
                "cross" -> rod(-21f+u*5,97f,19f,-21f-u*5,86f,19f,1.6f,1.6f,GOLD)
            }
            finish=3
        }
        finish=2
        when(o) {
            "hat","witch" -> {
                ball(-8f,102f,1f,if(o=="witch")34f else 21f,3.5f,24f,d, res,.18f)
                if(o=="witch") rod(-8f,101f,1f,-19f,117f,-3f,20f,1f,d)
                else ball(-9f,105f,1f,17f,6f,17f,d,detail,.18f)
                gem(-17f,102f,23f,4.2f,GOLD)
            }
            "moon" -> for(i in -4..4) ball(-16f-6*cos(i*.44f),94f+6*sin(i*.44f),19f,
                2.5f-abs(i)*.43f,2.45f,2.5f,GOLD,9)
            "flower","leaf" -> {
                for(i in 0..6) ball(-20f+6.3f*cos(i*.8976f),93f+6.3f*sin(i*.8976f),18.5f,
                    4.4f,2.9f,3f,if(o=="flower")a else 0x81CCA3,detail,i*.8976f)
                ball(-20f,93f,20f,4.6f,4.6f,3.4f,GOLD)
            }
            "visor" -> {
                ball(0f,91f,19f,23f,5f,6f,INK,res)
                for(i in -2..2) box(i*5f,91f,25.1f-i*i*.15f,1.75f,1.4f,.65f,a)
            }
            "crown" -> gem(0f,106f,11f,7.5f,a)
            "star","horn","cat","lace" -> {
                gem(-18f,91f,20f,4.5f,GOLD)
                gem(-12f,94.5f,22f,2.6f,IVORY)
            }
            "cap" -> {
                ball(0f,101f,0f,26f,9.5f,24f,d,res)
                ball(0f,96f,17f,25f,2.4f,15f,d,res)
                gem(0f,102f,23f,3.4f,IVORY)
            }
        }
    }.mesh()

    fun beast(id: String,c: Int,small: Boolean) = StudioMesh(if(small)8 else 18).apply {
        val light=mix(c,IVORY,4)
        joint=1
        finish=2
        ball(0f,54f,0f,40f,36f,33f,c)
        ball(0f,51f,16f,35f,23f,21f,INK)
        for(k in 0..1) {
            val u=2f*k-1
            if(id!="miner" && id!="flash") ball(12*u,52f,36f,4.5f,8f,3f,0xCCFFFF)
            else if(k==0) {
                ball(0f,52f,35f,12f,12f,6f,c)
                ball(-3f,55f,40f,4f,4f,2f,IVORY)
            }
            joint=5+k
            when(id) {
                "bug" -> {
                    ball(u*36,66f,-3f,23f,11f,6f,IVORY,detail,u*.42f)
                    rod(u*9,81f,1f,u*21,99f,1f,2f,1.7f,INK)
                    ball(u*21,99f,1f,5f,5f,5f,c)
                }
                "spam" -> ball(u*40,60f,0f,11f,19f,14f,light)
                "leak","ghost" -> for(j in 0..1) rod(u*(10f+14*j),31f,0f,u*(12f+17*j),7f+j*4,2f,12f,1f,c)
                "miner","heat" -> rod(u*23,73f,0f,u*30,103f,1f,14f,.5f,light,6)
                else -> gemWing(u,light)
            }
            joint=1
        }
        if(id=="heat" || id=="flash" || id=="leak") rod(0f,81f,0f,5f,111f,0f,19f,0f,c)
    }.mesh()
    private fun StudioMesh.gemWing(u: Float,c: Int) = rod(u*32,55f,0f,u*62,69f,0f,12f,.2f,c,5)
}
