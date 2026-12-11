package ir.RSL.BefresBere.feature.ajan
import ir.RSL.BefresBere.core.orchestrationapi.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.delay
@Composable fun AjanScreen(monitor:PersistentOperationMonitor,modifier:Modifier=Modifier){var events by remember{mutableStateOf(emptyList<DispatchEvent>())};LaunchedEffect(monitor){events=monitor.recentOperations(200);monitor.observeOperations().collect{events=(listOf(it)+events).distinctBy{e->e.id}.take(200)}}
 LaunchedEffect(monitor){while(true){delay(2000);monitor.refreshFromDisk();events=monitor.recentOperations(200)}};Column(modifier.fillMaxSize(),verticalArrangement=Arrangement.spacedBy(10.dp)){Text("آژان",style=MaterialTheme.typography.headlineSmall);Text("نمایش فقط‌خواندنی تاریخچه اجرای اتوماسیون‌ها و وضعیت درخواست‌ها.",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant);Text("آخرین رویدادها: "+events.size,style=MaterialTheme.typography.titleMedium);if(events.isEmpty())Text("هنوز رویدادی ثبت نشده است.",color=MaterialTheme.colorScheme.onSurfaceVariant);LazyColumn(verticalArrangement=Arrangement.spacedBy(8.dp)){items(events,key={it.id}){e->Card(Modifier.fillMaxWidth()){Column(Modifier.padding(12.dp)){Row{Text(e.state.name,style=MaterialTheme.typography.titleSmall);Spacer(Modifier.weight(1f));Text(java.text.DateFormat.getDateTimeInstance().format(java.util.Date(e.occurredAtEpochMillis)),style=MaterialTheme.typography.labelSmall)};Text("درخواست: "+e.dispatchId,style=MaterialTheme.typography.bodySmall);Text("اتوماسیون: "+e.automationId+" • اتصال: "+e.connectionId,style=MaterialTheme.typography.bodySmall);Text(e.detailsJson,style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)}}}}}}
