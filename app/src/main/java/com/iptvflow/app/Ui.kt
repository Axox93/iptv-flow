@file:OptIn(androidx.tv.material3.ExperimentalTvMaterial3Api::class, androidx.compose.foundation.ExperimentalFoundationApi::class)
package com.iptvflow.app

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.shape.RoundedCornerShape


import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.focus.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.*
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.paging.compose.collectAsLazyPagingItems
import coil.compose.AsyncImage
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.input.InputMode
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.input.key.*
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

val Electric=Color(0xFF009DFF)
val Night=Color(0xFF070E1C)
val Panel=Color(0xFF121E31)
val LocalTv=staticCompositionLocalOf { false }
val LocalLanguage=staticCompositionLocalOf { "fr" }

@Composable fun FlowButton(label: String,onClick: ()->Unit,modifier: Modifier=Modifier,accent: Boolean=false,enabled: Boolean=true) {
    val text=tr(label)
    if(LocalTv.current) androidx.tv.material3.Button(onClick=onClick,modifier=modifier,enabled=enabled,
        colors=androidx.tv.material3.ButtonDefaults.colors(containerColor=if(accent) Electric else Panel,contentColor=Color.White,focusedContainerColor=Electric,focusedContentColor=Color.White),
        border=androidx.tv.material3.ButtonDefaults.border(focusedBorder=androidx.tv.material3.Border(BorderStroke(2.dp,Color(0xFF77DDFF))))) { androidx.tv.material3.Text(text,maxLines=2) }
    else Button(onClick=onClick,modifier=modifier,enabled=enabled,shape=RoundedCornerShape(12.dp),colors=ButtonDefaults.buttonColors(containerColor=if(accent) Electric else MaterialTheme.colorScheme.surfaceVariant,contentColor=MaterialTheme.colorScheme.onSurface)) { Text(text,maxLines=2) }
}

@Composable fun FlowRoot(vm: FlowViewModel,tv: Boolean,inPip: Boolean) {
    val inputMode=LocalInputModeManager.current
    LaunchedEffect(tv) { if(tv) inputMode.requestInputMode(InputMode.Keyboard) }
    val settings by vm.settings.collectAsStateWithLifecycle()
    val accounts by vm.accounts.collectAsStateWithLifecycle()
    val account by vm.account.collectAsStateWithLifecycle()
    val screen by vm.screen.collectAsStateWithLifecycle()
    val playback by vm.playback.collectAsStateWithLifecycle()
    val url by vm.playbackUrl.collectAsStateWithLifecycle()
    val error by vm.error.collectAsStateWithLifecycle()
    val busy by vm.busy.collectAsStateWithLifecycle()
    val status by vm.status.collectAsStateWithLifecycle()
    val refreshSummary by vm.refreshSummary.collectAsStateWithLifecycle()
    val refreshChoice by vm.refreshChoice.collectAsStateWithLifecycle()
    val pending by vm.pendingProtected.collectAsStateWithLifecycle()
    val currentKind by vm.kind.collectAsStateWithLifecycle()
    val stateHolder=rememberSaveableStateHolder()
    val dark=if(settings.dark) darkColorScheme(primary=Electric,background=Night,surface=Night,surfaceVariant=Panel,onSurface=Color(0xFFF4F7FF),onBackground=Color.White) else lightColorScheme(primary=Color(0xFF006FC4))
    CompositionLocalProvider(LocalTv provides tv,LocalLanguage provides settings.language) {
        androidx.tv.material3.MaterialTheme {
            MaterialTheme(colorScheme=dark) {
                Surface(Modifier.fillMaxSize()) {
                    BackHandler(enabled=playback!=null || screen!="home") { vm.back() }
                    if(playback?.preview==false) FlowPlayer(vm,playback!!,url,Modifier.fillMaxSize(),inPip)
                    else Column(Modifier.fillMaxSize().background(Brush.radialGradient(listOf(if(settings.dark) Color(0xFF102B49) else Color(0xFFD7ECFF),MaterialTheme.colorScheme.background),radius=1600f)).safeDrawingPadding().padding(if(tv) 28.dp else 16.dp)) {
                        if(busy) {
                            LinearProgressIndicator(Modifier.fillMaxWidth())
                            Text(tr(status),fontSize=if(tv) 16.sp else 13.sp,modifier=Modifier.padding(vertical=6.dp))
                        } else if(refreshSummary.isNotBlank()) {
                            Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                                Text(refreshSummary,Modifier.weight(1f),fontSize=if(tv) 15.sp else 12.sp)
                                FlowButton("Fermer",{ vm.refreshSummary.value="" })
                            }
                        }
                        if(screen=="downloads" || screen=="download_settings") {
                            Header(vm,screen,account?.name ?: "Mode hors connexion")
                            Spacer(Modifier.height(16.dp))
                            if(screen=="downloads") DownloadsScreen(vm) else DownloadSettingsScreen(vm)
                        }
                        else if(accounts.isEmpty() || screen=="login") LoginScreen(vm,accounts.isNotEmpty())
                        else if(account==null) { CircularProgressIndicator() }
                        else {
                            Header(vm,screen,account!!.name)
                            Spacer(Modifier.height(16.dp))
                            stateHolder.SaveableStateProvider("${account!!.id}:$screen:${currentKind.name}") { when(screen) {
                                "home" -> HomeScreen(vm)
                                "catalog" -> CatalogScreen(vm)
                                "groups" -> GroupsScreen(vm)
                                "detail" -> DetailScreen(vm)
                                "settings" -> SettingsScreen(vm)
                                "search" -> SearchScreen(vm)
                                "library" -> LibraryScreen(vm)
                                "epg" -> EpgScreen(vm)
                            } }
                        }
                    }
                    if(refreshChoice) AlertDialog(onDismissRequest={ vm.refreshChoice.value=false },title={ Text(tr("Actualiser le catalogue")) },text={
                        Column(verticalArrangement=Arrangement.spacedBy(8.dp)) {
                            Text(tr("Les contenus enregistrés restent consultables pendant la mise à jour."))
                            FlowButton("Tout le catalogue",{ vm.refresh() },Modifier.fillMaxWidth())
                            Kind.entries.forEach { k -> FlowButton("${k.label} uniquement",{ vm.refresh(setOf(k)) },Modifier.fillMaxWidth()) }
                        }
                    },confirmButton={ FlowButton("Annuler",{ vm.refreshChoice.value=false }) })
                    if(error!=null) AlertDialog(onDismissRequest={ vm.error.value=null },title={ Text(tr("Information")) },text={ Text(tr(error!!)) },confirmButton={ FlowButton("Fermer",{ vm.error.value=null }) })
                    if(pending!=null) PinDialog("Contrôle parental",onDismiss={ vm.pendingProtected.value=null },onConfirm={ vm.checkProtected(it) })
                    DownloadDialog(vm)
                    val sharingPrompt by vm.sharingPrompt.collectAsStateWithLifecycle()
                    if(sharingPrompt) SharingConsentDialog(vm.sharing.config.operator,
                        onAccept={ vm.sharingPrompt.value=false; vm.task { vm.sharing.accept() } },
                        onDecline={ vm.sharingPrompt.value=false; vm.task { vm.sharing.decline() } })
                    val offlinePin by vm.pendingOffline.collectAsStateWithLifecycle()
                    if(offlinePin!=null) PinDialog("Contrôle parental",{ vm.pendingOffline.value=null },{ vm.unlockOffline(it) })
                }
            }
        }
    }
}

@Composable fun Header(vm: FlowViewModel,screen: String,name: String) {
    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)) {
        if(screen!="home") FlowButton("‹",onClick={ vm.back() })
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                Icon(FlowIcons.LiveTv,null,tint=Electric,modifier=Modifier.size(30.dp))
                Text("IPTV",fontSize=24.sp,fontWeight=FontWeight.Bold); Text("Flow",fontSize=24.sp,fontWeight=FontWeight.Bold,color=Electric)
            }
            Text(name,maxLines=1,overflow=TextOverflow.Ellipsis,fontSize=12.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
        }
        FlowIcon(FlowIcons.Search,"Rechercher") { vm.navigate("search") }
        FlowIcon(FlowIcons.Refresh,"Actualiser") { vm.requestRefresh() }
        FlowIcon(FlowIcons.Settings,"Réglages") { vm.navigate("settings") }
    }
}
@Composable fun FlowIcon(icon: ImageVector,label: String,onClick: ()->Unit) {
    if(LocalTv.current) FlowButton(when { label=="Rechercher"->"⌕"; label=="Actualiser"->"↻"; label.contains("télécharg",true)->"↓"; else->"⚙" },onClick,Modifier.semanticsLabel(tr(label)))
    else IconButton(onClick=onClick) { Icon(icon,tr(label)) }
}
fun Modifier.semanticsLabel(label: String): Modifier = this.then(Modifier.semantics { contentDescription=label })

@Composable fun LoginScreen(vm: FlowViewModel,canBack: Boolean) {
    var name by rememberSaveable { mutableStateOf("") }
    var server by rememberSaveable { mutableStateOf("") }
    var user by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var show by remember { mutableStateOf(false) }
    val busy by vm.busy.collectAsStateWithLifecycle()
    val tv=LocalTv.current
    Box(Modifier.fillMaxSize(),contentAlignment=Alignment.Center) {
        Column(Modifier.widthIn(max=520.dp).verticalScroll(rememberScrollState()),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(12.dp)) {
            Icon(FlowIcons.LiveTv,null,tint=Electric,modifier=Modifier.size(60.dp))
            Row { Text("IPTV ",fontSize=38.sp,fontWeight=FontWeight.Bold); Text("Flow",fontSize=38.sp,color=Electric,fontWeight=FontWeight.Bold) }
            Text(tr("Connectez votre abonnement IPTV"),color=MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(8.dp))
            Field(name,{ name=it },"Nom de l’abonnement")
            Field(server,{ server=it },"Adresse du serveur",placeholder="https://serveur:port")
            Field(user,{ user=it },"Identifiant")
            Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                FlowTextField(password,{ password=it },if(tv) Modifier.weight(1f) else Modifier.fillMaxWidth(),label={ Text(tr("Mot de passe")) },singleLine=true,visualTransformation=if(show) VisualTransformation.None else PasswordVisualTransformation(),keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Password),trailingIcon=if(tv) null else ({ IconButton(onClick={ show=!show }) { Icon(if(show) FlowIcons.VisibilityOff else FlowIcons.Visibility,tr("Afficher le mot de passe")) } }),shape=RoundedCornerShape(12.dp))
                // A sibling TV button avoids the text field's internal D-pad handler consuming OK.
                if(tv) FlowButton(if(show) "Masquer" else "Afficher",{ show=!show },Modifier.semanticsLabel(tr("Afficher le mot de passe")))
            }
            FlowButton(if(busy) "Connexion en cours…" else "Se connecter",{ vm.login(name,server,user,password); password="" },Modifier.fillMaxWidth(),accent=true,enabled=!busy && listOf(name,server,user,password).all { it.isNotBlank() })
            if(server.trim().startsWith("http://")) Text(tr("Ce serveur utilise HTTP : les échanges réseau ne sont pas chiffrés."),fontSize=12.sp)
            Text(tr("IPTV Flow ne fournit aucun abonnement ni contenu. Connectez uniquement vos contenus autorisés."),fontSize=12.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
            FlowButton("Téléchargements hors connexion",{ vm.navigate("downloads") },Modifier.fillMaxWidth())
            if(canBack) FlowButton("Retour",{ vm.back() })
        }
    }
}
@Composable fun Field(value: String,onChange: (String)->Unit,label: String,modifier: Modifier=Modifier,placeholder: String="") {
    FlowTextField(value,onChange,modifier.fillMaxWidth(),label={ Text(tr(label)) },placeholder={ Text(placeholder) })
}

// D-pad focus alone must not start an IME session. OK explicitly activates editing.
@Composable fun FlowTextField(
    value: String,onChange: (String)->Unit,modifier: Modifier=Modifier,
    label: @Composable ()->Unit,placeholder: (@Composable ()->Unit)?=null,
    singleLine: Boolean=true,visualTransformation: VisualTransformation=VisualTransformation.None,
    keyboardOptions: KeyboardOptions=KeyboardOptions.Default,
    trailingIcon: (@Composable ()->Unit)?=null,shape: Shape=RoundedCornerShape(12.dp)
) {
    val tv=LocalTv.current
    var editing by remember { mutableStateOf(false) }
    var fieldFocused by remember { mutableStateOf(false) }
    var keyboardWasVisible by remember { mutableStateOf(false) }
    val imeVisible=WindowInsets.ime.getBottom(LocalDensity.current)>0
    val keyboard=LocalSoftwareKeyboardController.current
    val focus=LocalFocusManager.current
    val view=LocalView.current
    LaunchedEffect(imeVisible,tv) {
        if(tv) {
            if(!imeVisible && keyboardWasVisible) editing=false
            keyboardWasVisible=imeVisible
        }
    }
    BackHandler(enabled=tv && editing) { editing=false; keyboard?.hide() }
    LaunchedEffect(editing,tv) {
        if(tv && editing) { withFrameNanos { }; keyboard?.show() }
    }
    OutlinedTextField(value,onChange,modifier.onFocusChanged { fieldFocused=it.isFocused; if(!it.isFocused) editing=false }
        .onPreviewKeyEvent { event ->
            if(!tv || !fieldFocused) false
            else if(event.key==Key.DirectionCenter || event.key==Key.Enter || event.key==Key.NumPadEnter) {
                if(event.type==KeyEventType.KeyUp) { editing=true; keyboard?.show() }
                true
            } else if(event.type==KeyEventType.KeyDown && (event.key==Key.DirectionDown || event.key==Key.DirectionUp) &&
                (!editing || ViewCompat.getRootWindowInsets(view)?.isVisible(WindowInsetsCompat.Type.ime())!=true)) {
                // Root insets update before Compose's animated insets when Back dismisses the IME.
                editing=false
                focus.moveFocus(if(event.key==Key.DirectionDown) FocusDirection.Down else FocusDirection.Up)
                true
            } else false
        },label=label,placeholder=placeholder,singleLine=singleLine,
        readOnly=tv && !editing,visualTransformation=visualTransformation,
        keyboardOptions=keyboardOptions,trailingIcon=trailingIcon,shape=shape)
}

@Composable fun HomeScreen(vm: FlowViewModel) {
    val watches by vm.watches.collectAsStateWithLifecycle()
    val lastKind by vm.kind.collectAsStateWithLifecycle()
    val downloads by vm.offline.rows.collectAsStateWithLifecycle()
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(24.dp)) {
        Spacer(Modifier.height(if(LocalTv.current) 20.dp else 8.dp))
        Text(tr("Votre divertissement, simplement."),fontSize=if(LocalTv.current) 28.sp else 24.sp,fontWeight=FontWeight.SemiBold)
        BoxWithConstraints {
            val wide=maxWidth>540.dp
            if(wide) Row(horizontalArrangement=Arrangement.spacedBy(18.dp)) { Kind.entries.forEach { k -> HomeCard(k,Modifier.weight(1f).height(210.dp),initialFocus=k==lastKind) { vm.open(k) } } }
            else Column(verticalArrangement=Arrangement.spacedBy(12.dp)) { Kind.entries.forEach { k -> HomeCard(k,Modifier.fillMaxWidth().height(148.dp),initialFocus=k==lastKind) { vm.open(k) } } }
        }
        Row(horizontalArrangement=Arrangement.spacedBy(12.dp)) {
            listOf("Favoris" to "favorites","Reprendre" to "continue","Historique" to "history").forEach { (label,section) -> FlowButton(label,{ vm.section.value=section; vm.navigate("library") },Modifier.weight(1f)) }
        }
        FocusCard(Modifier.fillMaxWidth().height(90.dp),Color(0xFF064977),{ vm.navigate("downloads") }) {
            Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(14.dp)) {
                Icon(FlowIcons.Download,null,tint=Electric,modifier=Modifier.size(36.dp))
                Text("Téléchargements (${downloads.size})",fontSize=22.sp,fontWeight=FontWeight.Bold)
            }
        }
        val continued=watches.filter { it.kind!="TV" && it.position>0 && !it.watched }.take(10)
        if(continued.isNotEmpty()) {
            Text(tr("Reprendre la lecture"),fontWeight=FontWeight.Bold,fontSize=20.sp)
            LazyRow(horizontalArrangement=Arrangement.spacedBy(12.dp),modifier=Modifier.height(225.dp)) { items(continued,key={it.kind+it.id}) { w -> ContentTile(Content(w.account,w.kind,w.id,w.category,w.title,w.image,extension=w.extension),w,Modifier.width(130.dp),{ vm.task { vm.repo.dao.content(w.account,w.kind,w.id)?.let { vm.choose(it) } } },{}) } }
        }
    }
}
@Composable fun HomeCard(k: Kind,modifier: Modifier,initialFocus: Boolean=false,onClick: ()->Unit) {
    val requester=remember { FocusRequester() }
    val tv=LocalTv.current
    LaunchedEffect(initialFocus,tv) { if(initialFocus && tv) { withFrameNanos {}; requester.requestFocus() } }
    val color=when(k) { Kind.TV->Color(0xFF007CEB); Kind.FILM->Color(0xFFB91D50); Kind.SERIES->Color(0xFF6836BD) }
    val icon=when(k) { Kind.TV->FlowIcons.LiveTv; Kind.FILM->FlowIcons.Movie; Kind.SERIES->FlowIcons.VideoLibrary }
    FocusCard(modifier.focusRequester(requester),color,onClick) {
        Icon(icon,null,modifier=Modifier.size(62.dp),tint=Color.White)
        Spacer(Modifier.height(14.dp)); Text(tr(k.label),fontSize=30.sp,fontWeight=FontWeight.Bold,color=Color.White)
    }
}
@Composable fun FocusCard(modifier: Modifier=Modifier,color: Color=Panel,onClick: ()->Unit,onLongClick: ()->Unit={},content: @Composable ColumnScope.()->Unit) {
    val tv=LocalTv.current
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if(focused) 1.035f else 1f,label="focus")
    Column(modifier.graphicsLayer { scaleX=scale; scaleY=scale }.focusProperties { if(tv) canFocus=true }.onFocusChanged { focused=it.isFocused }.border(if(focused) 3.dp else 1.dp,if(focused) Color(0xFF64D9FF) else color.copy(alpha=0.7f),RoundedCornerShape(16.dp)).clip(RoundedCornerShape(16.dp)).background(Brush.linearGradient(listOf(color,color.copy(alpha=0.38f)))).combinedClickable(onClick=onClick,onLongClick=onLongClick).padding(12.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.Center,content=content)
}

@Composable fun CatalogScreen(vm: FlowViewModel) {
    val kind by vm.kind.collectAsStateWithLifecycle()
    val groups by vm.groups.collectAsStateWithLifecycle()
    val category by vm.category.collectAsStateWithLifecycle()
    val query by vm.query.collectAsStateWithLifecycle()
    val sort by vm.sort.collectAsStateWithLifecycle()
    val selected by vm.selected.collectAsStateWithLifecycle()
    val watches by vm.watches.collectAsStateWithLifecycle()
    val items=vm.contents.collectAsLazyPagingItems()
    var contextItem by remember { mutableStateOf<Content?>(null) }
    Column(verticalArrangement=Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)) {
            Text(tr(kind.label),fontSize=24.sp,fontWeight=FontWeight.Bold,modifier=Modifier.weight(1f))
            FlowButton("Gérer mes groupes",{ vm.closePlayer(); vm.navigate("groups") })
            if(kind==Kind.TV) FlowButton("Dernière chaîne",{ vm.lastChannel() })
        }
        Row(horizontalArrangement=Arrangement.spacedBy(10.dp),verticalAlignment=Alignment.CenterVertically) {
            Field(query,{ vm.search(it) },if(kind==Kind.TV) "Rechercher une chaîne" else "Rechercher un titre",Modifier.weight(1f))
            if(kind!=Kind.TV) {
                var menu by remember { mutableStateOf(false) }
                Box { FlowButton("Trier",{ menu=true }); DropdownMenu(menu,{ menu=false }) { listOf("alpha" to "Ordre alphabétique","added" to "Date d’ajout","year" to "Année","rating" to "Note").forEach { (id,label) -> DropdownMenuItem(text={ Text(tr(label)+(if(id==sort) " ✓" else "")) },onClick={ vm.sort.value=id; menu=false }) } } }
            }
        }
        BoxWithConstraints(Modifier.weight(1f)) {
            val wide=maxWidth>700.dp
            Row(horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                if(wide) GroupSidebar(vm,groups,category,Modifier.width(if(LocalTv.current) 180.dp else 170.dp))
                Column(Modifier.weight(1f)) {
                    if(!wide) LazyRow(horizontalArrangement=Arrangement.spacedBy(6.dp)) { item { FlowButton("Tous",{ vm.category.value="" },accent=category.isEmpty()) }; items(groups.filter { it.visible },key={ it.id }) { g -> FlowButton(g.name,{ vm.category.value=g.id },accent=category==g.id) } }
                    if(items.itemCount==0) EmptyState("Aucun contenu visible",if(groups.isEmpty()) "Actualisez le catalogue ou vérifiez votre abonnement." else "Vérifiez la recherche et les groupes masqués.")
                    else if(kind==Kind.TV) LazyColumn(state=rememberLazyListState(),verticalArrangement=Arrangement.spacedBy(5.dp),modifier=Modifier.fillMaxSize().focusRestorer()) {
                        items(items.itemCount,key={ index -> items.peek(index)?.id ?: "loading$index" }) { index -> items[index]?.let { c -> ChannelTile(c,selected?.id==c.id,{ vm.choose(c) },{ contextItem=c }) } }
                    }
                    else LazyVerticalGrid(columns=GridCells.Adaptive(if(LocalTv.current) 135.dp else 140.dp),state=rememberLazyGridState(),horizontalArrangement=Arrangement.spacedBy(12.dp),verticalArrangement=Arrangement.spacedBy(14.dp),modifier=Modifier.focusRestorer()) {
                        items(items.itemCount,key={ index -> items.peek(index)?.id ?: "loading$index" }) { index -> items[index]?.let { c -> ContentTile(c,watches.find { it.kind==c.kind && it.id==c.id },Modifier,{ vm.choose(c) },{ contextItem=c },restoreFocus=selected?.id==c.id) } }
                    }
                }
                if(wide && kind==Kind.TV) TvPreview(vm,Modifier.weight(1.05f))
            }
        }
        if(kind==Kind.TV && selected!=null) FlowButton("Regarder ${selected!!.title}",{ vm.play(selected!!) },accent=true)
    }
    if(contextItem!=null) AlertDialog(onDismissRequest={ contextItem=null },title={ Text(contextItem!!.title) },text={ Text(tr("Options du contenu")) },confirmButton={ FlowButton("Favori ±",{ vm.toggleFavorite(contextItem!!); contextItem=null }) },dismissButton={ FlowButton("Fermer",{ contextItem=null }) })
}
@Composable fun GroupSidebar(vm: FlowViewModel,groups: List<GroupRow>,category: String,modifier: Modifier) {
    LazyColumn(modifier.fillMaxHeight().clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha=0.4f)).padding(8.dp).focusRestorer(),verticalArrangement=Arrangement.spacedBy(5.dp)) {
        item { Text(tr("Groupes")+" (${groups.count { it.visible }})",fontWeight=FontWeight.Bold,modifier=Modifier.padding(8.dp)) }
        item { FlowButton("Tous",{ vm.category.value="" },Modifier.fillMaxWidth(),accent=category.isEmpty()) }
        items(groups.filter { it.visible },key={ it.id }) { g -> FlowButton((if(g.pinned) "★ " else "")+g.name,{ vm.closePlayer(); vm.category.value=g.id; vm.selected.value=null },Modifier.fillMaxWidth(),accent=category==g.id) }
    }
}
@Composable fun ChannelTile(c: Content,selected: Boolean,onClick: ()->Unit,onLong: ()->Unit) {
    val requester=remember { FocusRequester() }
    val tv=LocalTv.current
    LaunchedEffect(selected,tv) { if(selected && tv) requester.requestFocus() }
    FocusCard(Modifier.fillMaxWidth().focusRequester(requester),if(selected) Color(0xFF006BC9) else Panel,onClick,onLong) {
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)) {
            if(c.image.isNotEmpty()) AsyncImage(c.image,null,Modifier.size(44.dp),contentScale=ContentScale.Fit) else Icon(FlowIcons.LiveTv,null,tint=Electric)
            Text(c.title,Modifier.weight(1f),fontWeight=FontWeight.Medium,maxLines=2,color=Color.White)
            if(c.catchup>0) Icon(FlowIcons.History,tr("Rattrapage"),tint=Color.White,modifier=Modifier.size(18.dp))
        }
    }
}
@Composable fun ContentTile(c: Content,watch: Watch?,modifier: Modifier,onClick: ()->Unit,onLong: ()->Unit,restoreFocus: Boolean=false) {
    val requester=remember { FocusRequester() }
    val tv=LocalTv.current
    LaunchedEffect(restoreFocus,tv) { if(restoreFocus && tv) requester.requestFocus() }
    FocusCard(modifier.focusRequester(requester),Panel,onClick,onLong) {
        Box(Modifier.fillMaxWidth().aspectRatio(0.68f).clip(RoundedCornerShape(8.dp)).background(Color(0xFF182B42)),contentAlignment=Alignment.Center) {
            Icon(if(c.kind=="FILM") FlowIcons.Movie else FlowIcons.VideoLibrary,null,Modifier.size(40.dp),tint=Color(0xFF52718F))
            if(c.image.isNotEmpty()) AsyncImage(c.image,c.title,Modifier.fillMaxSize(),contentScale=ContentScale.Crop)
            if(watch?.favorite==true) Icon(FlowIcons.Favorite,tr("Favori"),Modifier.align(Alignment.TopEnd).padding(6.dp),tint=Electric)
        }
        if(watch!=null && watch.position>0 && watch.duration>0) LinearProgressIndicator(progress={ (watch.position.toFloat()/watch.duration).coerceIn(0f,1f) },modifier=Modifier.fillMaxWidth().height(4.dp),color=Electric)
        Spacer(Modifier.height(8.dp)); Text(c.title,maxLines=2,overflow=TextOverflow.Ellipsis,fontSize=14.sp,color=Color.White,modifier=Modifier.fillMaxWidth())
    }
}
@Composable fun TvPreview(vm: FlowViewModel,modifier: Modifier) {
    val selected by vm.selected.collectAsStateWithLifecycle()
    val play by vm.playback.collectAsStateWithLifecycle()
    val url by vm.playbackUrl.collectAsStateWithLifecycle()
    val epg by vm.epg.collectAsStateWithLifecycle()
    val busy by vm.detailBusy.collectAsStateWithLifecycle()
    Column(modifier.fillMaxHeight().verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(10.dp)) {
        if(play?.preview==true) FlowPlayer(vm,play!!,url,Modifier.fillMaxWidth().aspectRatio(16f/9).clip(RoundedCornerShape(12.dp)))
        else Box(Modifier.fillMaxWidth().aspectRatio(16f/9).background(Color.Black,RoundedCornerShape(12.dp)),contentAlignment=Alignment.Center) { Icon(FlowIcons.LiveTv,null,tint=Electric,modifier=Modifier.size(50.dp)) }
        Text(selected?.title ?: tr("Choisissez une chaîne"),fontSize=22.sp,fontWeight=FontWeight.Bold)
        if(busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        val now=System.currentTimeMillis()
        val programs=epg.filter { it.end>now }.take(2)
        programs.forEachIndexed { i,p -> Text((if(i==0) tr("En cours") else tr("Suivant"))+" · ${time(p.start)} – ${time(p.end)}",fontSize=12.sp,color=Electric); Text(p.title,fontWeight=FontWeight.SemiBold); if(i==0 && p.end>p.start) LinearProgressIndicator(progress={ ((now-p.start).toFloat()/(p.end-p.start)).coerceIn(0f,1f) },modifier=Modifier.fillMaxWidth()) }
        if(selected!=null) { FlowButton("Guide des programmes",{ vm.guide() }); FlowButton("Favori ±",{ vm.toggleFavorite(selected!!) }) }
        if(selected!=null && !busy && epg.isEmpty()) Text(tr("Guide indisponible auprès du fournisseur."),fontSize=13.sp)
    }
}
@Composable fun EmptyState(title: String,description: String="") {
    Column(Modifier.fillMaxWidth().padding(24.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(12.dp)) { Icon(FlowIcons.VideoLibrary,null,tint=Electric,modifier=Modifier.size(40.dp)); Text(tr(title),fontSize=20.sp); if(description.isNotEmpty()) Text(tr(description),color=MaterialTheme.colorScheme.onSurfaceVariant) }
}
fun time(timestamp: Long): String = if(timestamp>0) SimpleDateFormat("HH:mm",Locale.getDefault()).format(Date(timestamp)) else "—"
