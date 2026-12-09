package com.alrafidain.tik

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.FontWeight
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.*

private val BillGold = Color(0xFFD7B66E)
private val BillDark = Color(0xFF173328)
private val BillMuted = Color(0xFF78857D)

private data class BilliardBall(val id: Int, val x: Float, val y: Float, val pocketed: Boolean = false)
private data class BilliardInvite(val id: String, val points: Int, val inviter: SupabaseRepository.DiscoverProfile)

private fun initialBilliardBalls(): List<BilliardBall> = listOf(
    BilliardBall(0,190f,250f), BilliardBall(1,625f,250f),
    BilliardBall(2,647f,238f), BilliardBall(3,647f,262f),
    BilliardBall(4,669f,226f), BilliardBall(5,669f,250f),
    BilliardBall(6,669f,274f), BilliardBall(7,691f,214f),
    BilliardBall(8,691f,238f), BilliardBall(9,691f,262f)
)

private fun parseBilliardBalls(json: JSONArray?): List<BilliardBall> {
    if (json == null || json.length() == 0) return initialBilliardBalls()
    return (0 until json.length()).mapNotNull { i ->
        val b = json.optJSONObject(i) ?: return@mapNotNull null
        BilliardBall(b.optInt("id"), b.optDouble("x", 0.0).toFloat(),
            b.optDouble("y", 0.0).toFloat(), b.optBoolean("pocketed", false))
    }.ifEmpty { initialBilliardBalls() }
}

private fun billiardBallsJson(balls: List<BilliardBall>): JSONArray = JSONArray().apply {
    balls.forEach { b -> put(JSONObject().put("id",b.id).put("x",b.x).put("y",b.y).put("pocketed",b.pocketed)) }
}

private fun simulateBilliardShot(input: List<BilliardBall>, angle: Double, power: Double): List<BilliardBall> {
    data class MovingBall(val id:Int,var x:Double,var y:Double,var vx:Double=0.0,var vy:Double=0.0,var pocketed:Boolean=false)
    val balls=input.map { MovingBall(it.id,it.x.toDouble(),it.y.toDouble(),pocketed=it.pocketed) }.toMutableList()
    val cue=balls.firstOrNull { it.id==0 && !it.pocketed } ?: return input
    cue.vx=cos(angle)*(5.0+power*15.0); cue.vy=sin(angle)*(5.0+power*15.0)
    val pockets=listOf(78.0 to 78.0,450.0 to 70.0,822.0 to 78.0,78.0 to 422.0,450.0 to 430.0,822.0 to 422.0)
    repeat(720) {
        var moving=false
        balls.forEach { b ->
            if(b.pocketed)return@forEach
            b.x+=b.vx;b.y+=b.vy;b.vx*=.985;b.vy*=.985
            if(abs(b.vx)<.035)b.vx=0.0
            if(abs(b.vy)<.035)b.vy=0.0
            if(b.vx!=0.0||b.vy!=0.0)moving=true
            if(b.x<106){b.x=106.0;b.vx=abs(b.vx)*.88}
            if(b.x>794){b.x=794.0;b.vx=-abs(b.vx)*.88}
            if(b.y<106){b.y=106.0;b.vy=abs(b.vy)*.88}
            if(b.y>394){b.y=394.0;b.vy=-abs(b.vy)*.88}
            if(pockets.any { (px,py)->hypot(b.x-px,b.y-py)<24 }) {b.pocketed=true;b.vx=0.0;b.vy=0.0}
        }
        for(i in balls.indices) {
            val a=balls[i]; if(a.pocketed)continue
            for(j in i+1 until balls.size) {
                val b=balls[j];if(b.pocketed)continue
                val dx=b.x-a.x;val dy=b.y-a.y;val d=hypot(dx,dy)
                if(d>0.0&&d<22.0) {
                    val nx=dx/d;val ny=dy/d;val overlap=22.0-d
                    a.x-=nx*overlap*.5;a.y-=ny*overlap*.5;b.x+=nx*overlap*.5;b.y+=ny*overlap*.5
                    val rel=(a.vx-b.vx)*nx+(a.vy-b.vy)*ny
                    if(rel>0){a.vx-=rel*nx;a.vy-=rel*ny;b.vx+=rel*nx;b.vy+=rel*ny;moving=true}
                }
            }
        }
        if(!moving)return@repeat
    }
    val cueBall=balls.firstOrNull { it.id==0 }
    if(cueBall?.pocketed==true){cueBall.x=190.0;cueBall.y=250.0;cueBall.pocketed=false}
    return balls.map { BilliardBall(it.id,it.x.toFloat(),it.y.toFloat(),it.pocketed) }
}

@Composable
private fun BilliardBoardNative(
    balls: List<BilliardBall>,
    canShoot: Boolean,
    onShoot: (Double,Double)->Unit
) {
    var aim by remember { mutableStateOf<Offset?>(null) }
    Canvas(
        Modifier.fillMaxWidth().aspectRatio(1.8f).clip(RoundedCornerShape(14.dp))
            .pointerInput(canShoot, balls) {
                if (canShoot) {
                    var start: Offset? = null
                    var end: Offset? = null
                    detectDragGestures(
                        onDragStart = { p -> start=Offset(p.x*900f/size.width,p.y*500f/size.height);end=start;aim=end },
                        onDrag = { change,_ ->
                            end=Offset(change.position.x*900f/size.width,change.position.y*500f/size.height)
                            aim=end
                        },
                        onDragEnd = {
                            val cue=balls.firstOrNull { it.id==0 && !it.pocketed }
                            val p=end
                            if(cue!=null&&p!=null) {
                                val dx=p.x-cue.x;val dy=p.y-cue.y;val distance=hypot(dx,dy)
                                if(distance>14f)onShoot(atan2(dy.toDouble(),dx.toDouble()),(distance/180f).coerceIn(.12f,1f).toDouble())
                            }
                            start=null;end=null;aim=null
                        },
                        onDragCancel={start=null;end=null;aim=null}
                    )
                }
            }
    ) {
        val sx=size.width/900f;val sy=size.height/500f
        fun pos(x:Float,y:Float)=Offset(x*sx,y*sy)
        drawRect(Color(0xFF50351F))
        drawRect(Color(0xFF9A6A38),topLeft=pos(35f,35f),size=androidx.compose.ui.geometry.Size(size.width-70*sx,size.height-70*sy))
        drawRect(Color(0xFF116448),topLeft=pos(82f,82f),size=androidx.compose.ui.geometry.Size(size.width-164*sx,size.height-164*sy))
        drawRect(Color(0xFFD9B77B),topLeft=pos(82f,82f),size=androidx.compose.ui.geometry.Size(size.width-164*sx,size.height-164*sy),style=Stroke(4*sx))
        val pockets=listOf(78f to 78f,450f to 70f,822f to 78f,78f to 422f,450f to 430f,822f to 422f)
        pockets.forEach { (x,y)->drawCircle(Color(0xFF090807),radius=24*sx,center=pos(x,y)) }
        drawLine(Color(0x77F5E0B4),pos(290f,96f),pos(290f,404f),strokeWidth=1.5f*sx)
        balls.filter{!it.pocketed}.forEach { b ->
            val center=pos(b.x,b.y)
            val color=when(b.id){0->Color.White;9->Color(0xFF171717);else->listOf(Color(0xFFF1C232),Color(0xFF2869C7),Color(0xFFD94841),Color(0xFF7538A6),Color(0xFFF18A21),Color(0xFF287C52),Color(0xFFA13D3D),Color(0xFF252525))[((b.id-1).coerceIn(0,7))]}
            drawCircle(Color(0x55000000),radius=12*sx,center=Offset(center.x+2*sx,center.y+3*sy))
            drawCircle(color,radius=11*sx,center=center)
            if(b.id!=0){drawCircle(Color.White,radius=5.2f*sx,center=center)}
            if(b.id!=0){
                val paint=android.graphics.Paint().apply{this.color=android.graphics.Color.BLACK;textSize=8.5f*sx;textAlign=android.graphics.Paint.Align.CENTER;isFakeBoldText=true}
                drawContext.canvas.nativeCanvas.drawText(b.id.toString(),center.x,center.y+3*sx,paint)
            }
        }
        val cue=balls.firstOrNull{it.id==0&&!it.pocketed}
        if(cue!=null&&aim!=null&&canShoot){
            val a=aim!!
            val end=Offset(a.x*sx,a.y*sy)
            drawLine(Color.White,pos(cue.x,cue.y),end,strokeWidth=1.5f*sx)
            val dx=a.x-cue.x;val dy=a.y-cue.y;val angle=atan2(dy,dx)
            drawLine(Color(0xFFD9AD70),pos(cue.x-cos(angle)*100f,cue.y-sin(angle)*100f),pos(cue.x-cos(angle)*28f,cue.y-sin(angle)*28f),strokeWidth=5*sx)
        }
    }
}

@Composable
fun BilliardScreen(repository: SupabaseRepository, onBack: ()->Unit) {
    val scope=rememberCoroutineScope()
    val me=repository.currentUserId().orEmpty()
    var points by remember { mutableLongStateOf(0L) }
    var entry by remember { mutableIntStateOf(10) }
    var playMode by remember { mutableStateOf("random") }
    var searching by remember { mutableStateOf(false) }
    var friendName by remember { mutableStateOf("") }
    var friend by remember { mutableStateOf<SupabaseRepository.DiscoverProfile?>(null) }
    var invites by remember { mutableStateOf<List<BilliardInvite>>(emptyList()) }
    var activeId by remember { mutableStateOf<String?>(null) }
    var activeInfo by remember { mutableStateOf<JSONObject?>(null) }
    var matchRow by remember { mutableStateOf<JSONObject?>(null) }
    var balls by remember { mutableStateOf(initialBilliardBalls()) }
    var myClaim by remember { mutableStateOf<String?>(null) }
    var opponentClaim by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(true) }
    val scroll= rememberScrollState()

    suspend fun refreshWallet() { points=withContext(Dispatchers.IO){repository.loadBilliardPoints()} }
    suspend fun refreshInvites() {
        val rows=withContext(Dispatchers.IO){repository.billiardLoadInvites()}
        invites=rows.mapNotNull { row ->
            runCatching {
                val profile=withContext(Dispatchers.IO){repository.loadPublicProfile(row.optString("inviter_id"))}
                BilliardInvite(row.optString("id"),row.optInt("entry_points"),profile)
            }.getOrNull()
        }
    }
    suspend fun refreshMatch(id:String) {
        val match=withContext(Dispatchers.IO){repository.billiardLoadMatch(id)}
        if(match!=null)matchRow=match
        val info=withContext(Dispatchers.IO){repository.billiardGetMyActiveMatch()}
        if(info.optString("match_id")==id)activeInfo=info
        val latest=withContext(Dispatchers.IO){repository.billiardLoadLatestShot(id)}
        if(latest!=null){
            val payload=latest.optJSONObject("payload")?.optJSONObject("ball_state")?.optJSONArray("balls")
            if(payload!=null)balls=parseBilliardBalls(payload)
        }
        val claims=withContext(Dispatchers.IO){repository.billiardLoadClaims(id)}
        myClaim=null;opponentClaim=null
        for(i in 0 until claims.length()){
            val row=claims.optJSONObject(i)?:continue
            if(row.optString("user_id")==me)myClaim=row.optString("winner_id")
            else opponentClaim=row.optString("winner_id")
        }
        refreshWallet()
    }

    LaunchedEffect(Unit) {
        try {
            refreshWallet();refreshInvites()
            val current=withContext(Dispatchers.IO){repository.billiardGetMyActiveMatch()}
            if(current.optString("match_id").isNotBlank()){
                activeId=current.optString("match_id");activeInfo=current;refreshMatch(activeId!!)
            } else if(current.optString("status")=="waiting") searching=true
        } catch(e:Exception){message=e.message?: "تعذر تحميل بيانات اللعبة"}
        finally{loading=false}
    }
    LaunchedEffect(searching) {
        if(searching){
            while(searching){
                try{
                    val state=withContext(Dispatchers.IO){repository.billiardGetMyActiveMatch()}
                    if(state.has("match_id")){
                        val id=state.optString("match_id")
                        activeId=id;activeInfo=state;searching=false;refreshMatch(id)
                        message="تم العثور على منافس! بدأت المباراة."
                    }
                }catch(e:Exception){message=e.message?: "تعذر تحديث البحث"}
                delay(1800)
            }
        }
    }
    LaunchedEffect(activeId) {
        val id=activeId ?: return@LaunchedEffect
        while(activeId==id){
            try{
                refreshMatch(id)
                val status=matchRow?.optString("status").orEmpty()
                if(status=="completed"||status=="cancelled")break
            }catch(e:Exception){message=e.message?: "تعذر تحديث المباراة"}
            delay(1800)
        }
    }
    LaunchedEffect(Unit) {
        while(true){delay(8000);runCatching{refreshInvites();refreshWallet()}}
    }

    val status=matchRow?.optString("status") ?: activeInfo?.optString("status").orEmpty()
    val myTurn=matchRow?.optString("turn_user_id")==me
    val opponentId=activeInfo?.optString("opponent_id").orEmpty()
    val opponentName=activeInfo?.optString("opponent_name").orEmpty().ifBlank{"المنافس"}
    val hasNine=balls.any{it.id==9&&it.pocketed}

    fun loadInvite(invite:BilliardInvite, accept:Boolean) {
        scope.launch {
            busy=true;message=""
            try{
                val result=withContext(Dispatchers.IO){repository.billiardRespondInvite(invite.id,accept)}
                if(result.optString("match_id").isNotBlank()){
                    activeId=result.optString("match_id")
                    activeInfo=withContext(Dispatchers.IO){repository.billiardGetMyActiveMatch()}
                    refreshMatch(activeId!!)
                    message="بدأت مباراة الصديق."
                } else message=if(accept)"تعذر قبول الدعوة" else "تم رفض الدعوة"
                refreshInvites()
            }catch(e:Exception){message=e.message?: "تعذر الرد على الدعوة"}
            finally{busy=false}
        }
    }
    fun beginRandom() {
        scope.launch {
            busy=true;message=""
            try{
                val result=withContext(Dispatchers.IO){repository.billiardJoinRandom(entry)}
                if(result.optString("status")=="waiting"){
                    searching=true;message="نبحث عن لاعب اختار نفس قيمة الدخول…"
                } else if(result.optString("match_id").isNotBlank()){
                    activeId=result.optString("match_id");activeInfo=withContext(Dispatchers.IO){repository.billiardGetMyActiveMatch()}
                    refreshMatch(activeId!!);message="تم العثور على منافس!"
                }
            }catch(e:Exception){message=e.message?: "تعذر بدء البحث"}
            finally{busy=false}
        }
    }
    fun cancelSearch() {
        scope.launch {
            busy=true
            try{withContext(Dispatchers.IO){repository.billiardLeaveQueue()};searching=false;message="تم إلغاء البحث."}
            catch(e:Exception){message=e.message?: "تعذر إلغاء البحث"}
            finally{busy=false}
        }
    }
    fun findFriend() {
        scope.launch {
            busy=true;message=""
            try{friend=withContext(Dispatchers.IO){repository.billiardFindFriend(friendName)}}
            catch(e:Exception){friend=null;message=e.message?: "ما لقينا هذا الحساب"}
            finally{busy=false}
        }
    }
    fun inviteFriend() {
        val target=friend?:return
        scope.launch {
            busy=true;message=""
            try{withContext(Dispatchers.IO){repository.billiardSendInvite(target.id,entry)};message="انرسلت الدعوة لصديقك."}
            catch(e:Exception){message=e.message?: "تعذر إرسال الدعوة"}
            finally{busy=false}
        }
    }
    fun shoot(angle:Double,power:Double) {
        val id=activeId?:return
        if(!myTurn||busy)return
        scope.launch {
            busy=true;message=""
            try{
                val next=simulateBilliardShot(balls,angle,power)
                val arr=billiardBallsJson(next)
                val result=withContext(Dispatchers.IO){repository.billiardSubmitShot(id,angle,power,arr)}
                balls=next
                if(next.any{it.id==9&&it.pocketed}){
                    val winner=withContext(Dispatchers.IO){repository.billiardClaimResult(id,me,arr,result.optLong("turn_number"))}
                    message=if(winner.optString("status")=="completed")"مبروك! فزت بالمباراة." else "تم إرسال النتيجة وننتظر تأكيد المنافس."
                }
            }catch(e:Exception){message=e.message?: "تعذر إرسال الضربة"}
            finally{busy=false}
        }
    }
    fun claim(winner:String) {
        val id=activeId?:return
        scope.launch {
            busy=true;message=""
            try{
                val result=withContext(Dispatchers.IO){repository.billiardClaimResult(id,winner,billiardBallsJson(balls),matchRow?.optLong("turn_number")?:0L)}
                message=when(result.optString("status")){"completed"->"تم تأكيد النتيجة وتحويل نقاط المباراة للفائز.";"disputed"->"النتيجة مختلفة؛ تم تعليق التحويل للمراجعة.";else->"تم تسجيل إفادتك، بانتظار تأكيد الطرف الثاني."}
                refreshMatch(id)
            }catch(e:Exception){message=e.message?: "تعذر إرسال التأكيد"}
            finally{busy=false}
        }
    }
    fun cancelInactive() {
        val id=activeId?:return
        scope.launch {
            busy=true
            try{
                withContext(Dispatchers.IO){repository.billiardCancelMatch(id)}
                message="تم إلغاء المباراة وإرجاع النقاط للطرفين."
                activeId=null;activeInfo=null;matchRow=null;balls=initialBilliardBalls();refreshWallet()
            }catch(e:Exception){message=e.message?: "يمكن طلب الإلغاء بعد 3 دقائق دون نشاط"}
            finally{busy=false}
        }
    }

    Column(Modifier.fillMaxSize().background(Color(0xFFF6F7F5)).statusBarsPadding().navigationBarsPadding()) {
        Row(Modifier.fillMaxWidth().background(BillDark).padding(horizontal=14.dp,vertical=12.dp),verticalAlignment=Alignment.CenterVertically) {
            IconButton(onClick=onBack){Icon(Icons.Default.ArrowBack,contentDescription="رجوع",tint=Color.White)}
            Column(Modifier.weight(1f)){Text("🎱 بليارد الرافدين",color=Color.White,fontWeight=FontWeight.Bold,fontSize=18.sp);Text("نقاط لعب مستقلة",color=BillGold,fontSize=11.sp)}
            Icon(Icons.Default.SportsEsports,contentDescription=null,tint=BillGold,modifier=Modifier.size(26.dp))
        }
        if(message.isNotBlank())Text(message,Modifier.fillMaxWidth().padding(horizontal=12.dp,vertical=8.dp).clip(RoundedCornerShape(10.dp)).background(Color(0xFFFFF3D9)).padding(10.dp),color=Color(0xFF604717),fontSize=12.sp)
        if(loading)Box(Modifier.fillMaxSize(),contentAlignment=Alignment.Center){CircularProgressIndicator(color=BillGold)}
        else when {
            searching -> Column(Modifier.fillMaxWidth().weight(1f).padding(24.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.Center){
                CircularProgressIndicator(color=BillGold);Spacer(Modifier.height(14.dp));Text("نبحث عن منافس",fontWeight=FontWeight.Bold,fontSize=20.sp);Text("نطابقك ويا لاعب اختار $entry نقطة.",color=BillMuted);Spacer(Modifier.height(18.dp));Button(onClick={cancelSearch()},enabled=!busy,colors=ButtonDefaults.buttonColors(containerColor=BillDark)){Text("إلغاء البحث")}
            }
            activeId!=null && matchRow!=null -> Column(Modifier.weight(1f).verticalScroll(scroll).padding(12.dp),horizontalAlignment=Alignment.CenterHorizontally){
                if(status=="completed"){
                    Text(if(matchRow?.optString("winner_id")==me)"🏆 مبروك! فزت بالمباراة" else "انتهت المباراة",fontWeight=FontWeight.Bold,fontSize=22.sp,color=BillDark)
                    Text("تمت تسوية نقاط اللعب حسب نتيجة المباراة.",color=BillMuted)
                    Button(onClick={activeId=null;activeInfo=null;matchRow=null;balls=initialBilliardBalls()},colors=ButtonDefaults.buttonColors(containerColor=BillDark)){Text("العودة إلى البليارد")}
                }else if(status=="cancelled"){
                    Text("تم إلغاء المباراة وإرجاع النقاط",fontWeight=FontWeight.Bold,color=BillDark)
                    Button(onClick={activeId=null;activeInfo=null;matchRow=null},colors=ButtonDefaults.buttonColors(containerColor=BillDark)){Text("رجوع")}
                }else{
                    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically){
                        Column(horizontalAlignment=Alignment.CenterHorizontally){Text("أنت",fontWeight=FontWeight.Bold);Text("$points نقطة",fontSize=11.sp,color=BillMuted)}
                        Column(horizontalAlignment=Alignment.CenterHorizontally){Text("الجائزة",fontSize=11.sp,color=BillMuted);Text("${matchRow?.optInt("entry_points")?.times(2)?:0}",fontSize=26.sp,fontWeight=FontWeight.Black,color=BillGold);Text("نقطة",fontSize=10.sp)}
                        Column(horizontalAlignment=Alignment.CenterHorizontally){Text(opponentName,fontWeight=FontWeight.Bold);Text("المنافس",fontSize=11.sp,color=BillMuted)}
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(when(status){"awaiting_confirmation"->"بانتظار تأكيد النتيجة";"disputed"->"النتيجة قيد المراجعة";else->if(myTurn)"دورك — صوب واضرب" else "دور المنافس"},fontWeight=FontWeight.Bold,color=if(myTurn)Color(0xFF17734A)else BillMuted)
                    Spacer(Modifier.height(8.dp))
                    BilliardBoardNative(balls,myTurn&&status=="playing"&&!busy,::shoot)
                    Spacer(Modifier.height(8.dp))
                    Text("اسحب من الكرة البيضاء باتجاه التصويب ثم ارفع إصبعك للضرب.",fontSize=11.sp,color=BillMuted)
                    if(status=="awaiting_confirmation" && opponentClaim!=null){
                        Spacer(Modifier.height(10.dp));Text(if(opponentClaim==me)"خصمك يؤكد فوزك" else "خصمك يعلن فوزه",fontWeight=FontWeight.Bold)
                        Button(onClick={claim(opponentClaim!!)},enabled=!busy,colors=ButtonDefaults.buttonColors(containerColor=BillDark)){Text("تأكيد النتيجة")}
                        OutlinedButton(onClick={claim(if(opponentClaim==me)opponentId else me)},enabled=!busy){Text("اعتراض")}
                    } else if(status=="awaiting_confirmation"&&myClaim!=null) Text("أرسلت النتيجة، ننتظر تأكيد المنافس.",color=BillMuted,fontSize=12.sp)
                    if(status=="disputed"){
                        Text("اختَر النتيجة التي تؤكدها:",fontWeight=FontWeight.Bold)
                        Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
                            Button(onClick={claim(me)},enabled=!busy,colors=ButtonDefaults.buttonColors(containerColor=BillDark)){Text("فوزي")}
                            OutlinedButton(onClick={claim(opponentId)},enabled=!busy){Text("فوز المنافس")}
                        }
                    }
                    if(hasNine&&status=="playing")Button(onClick={claim(me)},enabled=!busy,colors=ButtonDefaults.buttonColors(containerColor=BillDark)){Text("إعلان فوزي")}
                    Spacer(Modifier.height(8.dp))
                    Text("الدخول: ${matchRow?.optInt("entry_points")?:0} نقطة لكل لاعب · الدور رقم ${matchRow?.optLong("turn_number")?:0}",fontSize=10.sp,color=BillMuted)
                    OutlinedButton(onClick={::cancelInactive},enabled=!busy){Icon(Icons.Default.Refresh,contentDescription=null);Text("طلب إلغاء بعد 3 دقائق دون نشاط")}
                }
            }
            else -> Column(Modifier.weight(1f).verticalScroll(scroll).padding(horizontal=14.dp,vertical=12.dp)) {
                Card(colors=CardDefaults.cardColors(containerColor=BillGold),shape=RoundedCornerShape(18.dp)){
                    Column(Modifier.fillMaxWidth().padding(18.dp)){
                        Text("رصيد ألعابك",fontSize=13.sp,color=Color(0xFF392B15));Text(points.toString(),fontSize=34.sp,fontWeight=FontWeight.Black,color=Color(0xFF241A0A));Text("منفصل عن عملات الهدايا والدعم",fontSize=11.sp,color=Color(0xFF49391E))
                    }
                }
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
                    FilterChip(selected=playMode=="random",onClick={playMode="random"},label={Text("لاعب عشوائي")},leadingIcon={Icon(Icons.Default.SportsEsports,contentDescription=null)})
                    FilterChip(selected=playMode=="friend",onClick={playMode="friend"},label={Text("دعوة صديق")},leadingIcon={Icon(Icons.Default.Tune,contentDescription=null)})
                }
                Spacer(Modifier.height(12.dp))
                Text("اختَر نقاط المباراة من 1 إلى 50",fontWeight=FontWeight.Bold,color=BillDark)
                Spacer(Modifier.height(8.dp))
                for(row in 0 until 5){
                    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){
                        for(col in 1..10){
                            val n=row*10+col
                            Box(Modifier.size(29.dp).clip(CircleShape).background(if(entry==n)BillGold else BillDark).clickable{entry=n},contentAlignment=Alignment.Center){
                                Text(n.toString(),fontSize=10.sp,fontWeight=FontWeight.Bold,color=if(entry==n)BillDark else Color.White)
                            }
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                }
                Text("يدفع كل لاعب $entry نقطة، والفائز يحصل على ${entry*2} نقطة.",fontSize=12.sp,color=BillMuted)
                Spacer(Modifier.height(12.dp))
                if(playMode=="random"){
                    Button(onClick=::beginRandom,enabled=!busy&&points>=entry,modifier=Modifier.fillMaxWidth(),colors=ButtonDefaults.buttonColors(containerColor=BillDark)){Text(if(busy)"جارٍ البحث…" else "العب الآن — مطابقة عشوائية")}
                }else{
                    OutlinedTextField(value=friendName,onValueChange={friendName=it;friend=null},modifier=Modifier.fillMaxWidth(),label={Text("اسم المستخدم")},singleLine=true)
                    Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
                        OutlinedButton(onClick=::findFriend,enabled=!busy){Text("بحث")}
                        if(friend!=null)Button(onClick=::inviteFriend,enabled=!busy&&points>=entry,colors=ButtonDefaults.buttonColors(containerColor=BillDark)){Text("إرسال دعوة بـ $entry")}
                    }
                    friend?.let{Text("اللاعب: ${it.displayName} (@${it.username})",fontSize=12.sp,color=BillMuted)}
                }
                if(points<entry)Text("رصيدك لا يكفي؛ اطلب من المدير إضافة نقاط اللعب.",color=Color(0xFFB85A34),fontSize=12.sp)
                if(invites.isNotEmpty()){
                    Spacer(Modifier.height(18.dp));Text("دعوات واردة",fontWeight=FontWeight.Bold,color=BillDark)
                    invites.forEach{inv->
                        Card(Modifier.fillMaxWidth().padding(vertical=4.dp),colors=CardDefaults.cardColors(containerColor=Color.White)){
                            Row(Modifier.fillMaxWidth().padding(10.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.SpaceBetween){
                                Column(Modifier.weight(1f)){Text(inviterName(inv.inviter),fontWeight=FontWeight.Bold);Text("${inv.points} نقطة دخول",fontSize=11.sp,color=BillMuted)}
                                Button(onClick={loadInvite(inv,true)},enabled=!busy,colors=ButtonDefaults.buttonColors(containerColor=BillDark)){Text("قبول")}
                                TextButton(onClick={loadInvite(inv,false)},enabled=!busy){Text("رفض")}
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun inviterName(profile: SupabaseRepository.DiscoverProfile): String =
    profile.displayName.ifBlank { profile.username }.ifBlank { "لاعب" }
