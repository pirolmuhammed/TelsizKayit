package com.telsiz.kayit

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.matchParentSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val db = Db(applicationContext)
        setContent {
            MaterialTheme {
                App(db)
            }
        }
    }
}

fun toast(c: Context, m: String) {
    Toast.makeText(c, m, Toast.LENGTH_LONG).show()
}

fun startSafely(c: Context, intent: Intent) {
    try {
        c.startActivity(intent)
    } catch (e: ActivityNotFoundException) {
        toast(c, "Bu işlem için uygun uygulama bulunamadı.")
    }
}

fun today(): String = SimpleDateFormat("dd.MM.yyyy", Locale("tr", "TR")).format(Date())

@Composable
fun App(db: Db) {
    val context = LocalContext.current
    var contacts by remember { mutableStateOf(db.all()) }
    var showForm by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Contact?>(null) }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv")
    ) { uri: Uri? ->
        if (uri != null) {
            try {
                val list = db.all()
                context.contentResolver.openOutputStream(uri)?.use {
                    it.write(Csv.export(list).toByteArray(Charsets.UTF_8))
                }
                toast(context, "Dışa aktarıldı: ${list.size} kayıt")
            } catch (e: Exception) {
                toast(context, "Dışa aktarılamadı: ${e.message}")
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            try {
                val text = context.contentResolver.openInputStream(uri)
                    ?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } ?: ""
                val result = Csv.importInto(db, text)
                contacts = db.all()
                toast(context, "${result.first} yeni kayıt, ${result.second} güncelleme")
            } catch (e: Exception) {
                toast(context, "İçe aktarılamadı: ${e.message}")
            }
        }
    }

    BackHandler(enabled = showForm) { showForm = false }

    if (showForm) {
        FormScreen(
            initial = editing,
            db = db,
            onBack = { showForm = false },
            onSaved = {
                contacts = db.all()
                showForm = false
            }
        )
    } else {
        ListScreen(
            contacts = contacts,
            onAdd = { editing = null; showForm = true },
            onOpen = { editing = it; showForm = true },
            onExport = { exportLauncher.launch("telsiz_kayit.csv") },
            onImport = { importLauncher.launch(arrayOf("*/*")) }
        )
    }
}

@Composable
fun Picker(
    label: String,
    value: String,
    emptyLabel: String,
    options: List<String>,
    onChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var open by remember { mutableStateOf(false) }
    Box(modifier) {
        OutlinedTextField(
            value = if (value.isEmpty()) emptyLabel else value,
            onValueChange = {},
            readOnly = true,
            singleLine = true,
            label = { Text(label) },
            trailingIcon = { Icon(Icons.Default.ArrowDropDown, contentDescription = null) },
            modifier = Modifier.fillMaxWidth()
        )
        Box(Modifier.matchParentSize().clickable { open = true })
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            options.forEach { o ->
                DropdownMenuItem(
                    text = { Text(if (o.isEmpty()) emptyLabel else o) },
                    onClick = {
                        onChange(o)
                        open = false
                    }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ListScreen(
    contacts: List<Contact>,
    onAdd: () -> Unit,
    onOpen: (Contact) -> Unit,
    onExport: () -> Unit,
    onImport: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    var region by remember { mutableStateOf("") }
    var city by remember { mutableStateOf("") }
    var menu by remember { mutableStateOf(false) }

    val filtered = contacts.filter { c ->
        val hay = listOf(c.callsign, c.name, c.city, c.qth, c.phone, c.email, c.note).joinToString(" ")
        (query.isBlank() || hay.contains(query.trim(), ignoreCase = true)) &&
            (region.isEmpty() || c.region == region) &&
            (city.isEmpty() || c.city == city)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Telsiz Kayıt Defteri") },
                actions = {
                    Box {
                        IconButton(onClick = { menu = true }) {
                            Icon(Icons.Default.MoreVert, contentDescription = "Menü")
                        }
                        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                            DropdownMenuItem(
                                text = { Text("CSV olarak dışa aktar") },
                                onClick = { menu = false; onExport() }
                            )
                            DropdownMenuItem(
                                text = { Text("CSV'den içe aktar") },
                                onClick = { menu = false; onImport() }
                            )
                        }
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = onAdd) {
                Icon(Icons.Default.Add, contentDescription = "Yeni kayıt")
            }
        }
    ) { pad ->
        Column(
            Modifier.padding(pad).padding(horizontal = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                singleLine = true,
                label = { Text("Ara (çağrı işareti, ad, telefon, QTH…)") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                modifier = Modifier.fillMaxWidth()
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Picker("Bölge", region, "Tümü", BOLGE_OPT, { region = it }, Modifier.weight(1f))
                Picker("İl", city, "Tümü", ILLER_OPT, { city = it }, Modifier.weight(1f))
            }
            Text("${filtered.size} kayıt", fontWeight = FontWeight.Bold)
            LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items(filtered, key = { it.callsign }) { c ->
                    Card(Modifier.fillMaxWidth().clickable { onOpen(c) }) {
                        Column(Modifier.padding(12.dp)) {
                            Text(c.callsign, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                            if (c.name.isNotEmpty()) Text(c.name)
                            val place = listOf(
                                c.city,
                                c.qth.let { if (it.isNotEmpty()) "QTH: $it" else "" },
                                c.region.let { if (it.isNotEmpty()) "Bölge $it" else "" }
                            ).filter { it.isNotEmpty() }.joinToString(" · ")
                            if (place.isNotEmpty()) Text(place, fontSize = 13.sp)
                            if (c.phone.isNotEmpty()) Text(c.phone, fontSize = 13.sp)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FormScreen(initial: Contact?, db: Db, onBack: () -> Unit, onSaved: () -> Unit) {
    val context = LocalContext.current
    var callsign by remember { mutableStateOf(initial?.callsign ?: "") }
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var city by remember { mutableStateOf(initial?.city ?: "") }
    var qth by remember { mutableStateOf(initial?.qth ?: "") }
    var region by remember { mutableStateOf(initial?.region ?: "") }
    var phone by remember { mutableStateOf(initial?.phone ?: "") }
    var email by remember { mutableStateOf(initial?.email ?: "") }
    var lastDate by remember { mutableStateOf(initial?.lastDate ?: "") }
    var freqMode by remember { mutableStateOf(initial?.freqMode ?: "") }
    var note by remember { mutableStateOf(initial?.note ?: "") }
    var error by remember { mutableStateOf("") }
    var existing by remember { mutableStateOf<Contact?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }

    fun entered(): Contact = Contact(
        callsign.trim().uppercase(), name.trim(), city, qth.trim(), region,
        phone.trim(), email.trim(), lastDate.trim(), freqMode.trim(), note.trim()
    )

    fun save() {
        val c = entered()
        if (c.callsign.isEmpty()) {
            error = "Çağrı işareti boş olamaz."
            return
        }
        if (initial != null) {
            db.upsert(c)
            onSaved()
            return
        }
        val ex = db.get(c.callsign)
        if (ex != null) {
            existing = ex
        } else {
            db.upsert(c)
            onSaved()
        }
    }

    existing?.let { ex ->
        AlertDialog(
            onDismissRequest = { existing = null },
            title = { Text("Zaten kayıtlı") },
            text = {
                Text("${ex.callsign} listede var. Dolu alanlarla güncellensin mi? Boş bıraktığınız alanlar eski haliyle kalır.")
            },
            confirmButton = {
                TextButton(onClick = {
                    db.upsert(ex.mergeWith(entered()))
                    existing = null
                    onSaved()
                }) { Text("Evet") }
            },
            dismissButton = { TextButton(onClick = { existing = null }) { Text("Hayır") } }
        )
    }

    if (confirmDelete && initial != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Kaydı sil") },
            text = { Text("${initial.callsign} kaydı silinsin mi? Bu işlem geri alınamaz.") },
            confirmButton = {
                TextButton(onClick = {
                    db.delete(initial.callsign)
                    confirmDelete = false
                    onSaved()
                }) { Text("Sil") }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Vazgeç") } }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (initial == null) "Yeni kayıt" else initial.callsign) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Geri")
                    }
                }
            )
        }
    ) { pad ->
        Column(
            Modifier
                .padding(pad)
                .padding(horizontal = 16.dp)
                .verticalScroll(rememberScrollState())
                .imePadding(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = callsign,
                onValueChange = { callsign = it; error = "" },
                label = { Text("Çağrı İşareti *") },
                singleLine = true,
                enabled = initial == null,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                modifier = Modifier.fillMaxWidth()
            )
            if (error.isNotEmpty()) {
                Text(error, color = MaterialTheme.colorScheme.error)
            }
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Ad Soyad") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                modifier = Modifier.fillMaxWidth()
            )
            Picker("İl", city, "(seçilmedi)", ILLER_OPT, { city = it }, Modifier.fillMaxWidth())
            OutlinedTextField(
                value = qth,
                onValueChange = { qth = it },
                label = { Text("QTH (bulunduğu yer)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                modifier = Modifier.fillMaxWidth()
            )
            Picker("Bölge", region, "(seçilmedi)", BOLGE_OPT, { region = it }, Modifier.fillMaxWidth())
            OutlinedTextField(
                value = phone,
                onValueChange = { phone = it },
                label = { Text("Telefon") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = email,
                onValueChange = { email = it },
                label = { Text("E-posta") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = lastDate,
                onValueChange = { lastDate = it },
                label = { Text("Son Görüşme (gg.aa.yyyy)") },
                singleLine = true,
                trailingIcon = { TextButton(onClick = { lastDate = today() }) { Text("Bugün") } },
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = freqMode,
                onValueChange = { freqMode = it },
                label = { Text("Frekans / Mod (ör. 145.500 FM)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text("Not") },
                minLines = 3,
                modifier = Modifier.fillMaxWidth()
            )
            Button(onClick = { save() }, modifier = Modifier.fillMaxWidth()) {
                Text(if (initial == null) "Kaydet" else "Güncelle")
            }
            if (initial != null) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedButton(
                        onClick = {
                            startSafely(context, Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + Uri.encode(phone.trim()))))
                        },
                        enabled = phone.isNotBlank(),
                        modifier = Modifier.weight(1f)
                    ) { Text("Ara") }
                    OutlinedButton(
                        onClick = {
                            startSafely(context, Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:" + email.trim())))
                        },
                        enabled = email.isNotBlank(),
                        modifier = Modifier.weight(1f)
                    ) { Text("E-posta") }
                    OutlinedButton(
                        onClick = { confirmDelete = true },
                        modifier = Modifier.weight(1f)
                    ) { Text("Sil") }
                }
            }
            Box(Modifier.padding(bottom = 24.dp))
        }
    }
}
