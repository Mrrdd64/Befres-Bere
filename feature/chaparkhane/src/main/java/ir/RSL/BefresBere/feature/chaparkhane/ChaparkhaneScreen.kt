package ir.RSL.BefresBere.feature.chaparkhane
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import ir.RSL.BefresBere.core.orchestrationapi.DispatchRequest
@Composable fun ChaparkhaneScreen(scheduler:PersistentDispatchScheduler,onRunDue:()->Unit,modifier:Modifier=Modifier){val scope=rememberCoroutineScope();var requests by remember{mutableStateOf(emptyList<DispatchRequest>())};suspend fun reload(){requests=scheduler.pending()};LaunchedEffect(scheduler){reload()};Column(modifier.fillMaxSize(),verticalArrangement=Arrangement.spacedBy(10.dp)){Text("چاپارخانه",style=MaterialTheme.typography.headlineSmall);Text("صف پایدار درخواست‌ها، زمان‌بندی و تلاش مجدد برای ارسال‌های ناموفق.",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant);Row(verticalAlignment=androidx.compose.ui.Alignment.CenterVertically){Text("در صف: "+requests.size,Modifier.weight(1f),style=MaterialTheme.typography.titleMedium);OutlinedButton(onClick={scope.launch{reload()}}){Text("تازه‌سازی")};Spacer(Modifier.width(8.dp));Button(enabled=requests.any{it.scheduledAtEpochMillis<=System.currentTimeMillis()},onClick=onRunDue){Text("اجرای موارد آماده") }};if(requests.isEmpty())Text("در حال حاضر درخواستی در صف نیست.",color=MaterialTheme.colorScheme.onSurfaceVariant);LazyColumn(verticalArrangement=Arrangement.spacedBy(8.dp)){items(requests,key={it.id}){r->Card(Modifier.fillMaxWidth()){Column(Modifier.padding(12.dp)){Text(r.method+" • "+r.connectionId,style=MaterialTheme.typography.titleSmall);Text("شناسه اتوماسیون: "+r.automationId,style=MaterialTheme.typography.bodySmall);Text("زمان اجرا: "+java.text.DateFormat.getDateTimeInstance().format(java.util.Date(r.scheduledAtEpochMillis)),style=MaterialTheme.typography.bodySmall);TextButton(onClick={scope.launch{scheduler.cancel(r.id);reload()}}){Text("لغو درخواست")}}}}}}}
