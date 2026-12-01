package com.amruta.budgetcalendar

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONArray
import org.json.JSONObject
import java.text.NumberFormat
import java.util.Locale

private val Ink = Color(0xFF102D2B)
private val Mint = Color(0xFFE3EFE9)
private val Green = Color(0xFF267357)
private val Amber = Color(0xFFF1B02C)
private val currency = NumberFormat.getNumberInstance(Locale("en", "IN"))
private fun money(n: Int) = "₹" + currency.format(n)

data class Expense(val id: Long, val day: Int, val amount: Int, val note: String)
data class Bill(val title: String, val amount: Int, val done: Boolean)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = getSharedPreferences("budget_data", MODE_PRIVATE)
        setContent {
            MaterialTheme(colorScheme = lightColorScheme(primary = Ink, secondary = Green, tertiary = Amber)) {
                BudgetApp(
                    load = { prefs.getString("expenses", null) },
                    save = { prefs.edit().putString("expenses", it).apply() },
                    loadBills = { prefs.getString("bills", null) },
                    saveBills = { prefs.edit().putString("bills", it).apply() },
                    loadReceipts = { prefs.getBoolean("lender", false) to prefs.getBoolean("pf", false) },
                    saveReceipts = { l, p -> prefs.edit().putBoolean("lender", l).putBoolean("pf", p).apply() }
                )
            }
        }
    }
}

@Composable
fun BudgetApp(load: () -> String?, save: (String) -> Unit, loadBills: () -> String?, saveBills: (String) -> Unit,
              loadReceipts: () -> Pair<Boolean, Boolean>, saveReceipts: (Boolean, Boolean) -> Unit) {
    var expenses by remember { mutableStateOf(readExpenses(load())) }
    var bills by remember { mutableStateOf(readBills(loadBills())) }
    val receipts = loadReceipts()
    var lenderReceived by remember { mutableStateOf(receipts.first) }
    var pfReceived by remember { mutableStateOf(receipts.second) }
    var selectedDay by remember { mutableIntStateOf(1) }
    var tab by remember { mutableStateOf(0) }
    var amount by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }

    val dailyBudget = 3218
    val totalSpent = expenses.sumOf { it.amount }
    val allowanceLeft = dailyBudget - totalSpent
    val pendingBills = bills.filter { !it.done }.sumOf { it.amount }
    val daySpent = expenses.filter { it.day == selectedDay }.sumOf { it.amount }
    val dayLimit = limitFor(selectedDay)

    fun persistExpenses(list: List<Expense>) {
        expenses = list
        val arr = JSONArray()
        list.forEach { arr.put(JSONObject().put("id", it.id).put("day", it.day).put("amount", it.amount).put("note", it.note)) }
        save(arr.toString())
    }
    fun persistBills(list: List<Bill>) {
        bills = list
        val arr = JSONArray()
        list.forEach { arr.put(JSONObject().put("title", it.title).put("amount", it.amount).put("done", it.done)) }
        saveBills(arr.toString())
    }

    Scaffold(
        containerColor = Color(0xFFF7F8F5),
        bottomBar = {
            NavigationBar(containerColor = Color.White) {
                NavigationBarItem(selected = tab == 0, onClick = { tab = 0 }, icon = { Icon(Icons.Default.CalendarMonth, null) }, label = { Text("Calendar") })
                NavigationBarItem(selected = tab == 1, onClick = { tab = 1 }, icon = { Icon(Icons.Default.AddCircle, null) }, label = { Text("Add") })
                NavigationBarItem(selected = tab == 2, onClick = { tab = 2 }, icon = { Icon(Icons.Default.ReceiptLong, null) }, label = { Text("Bills") })
                NavigationBarItem(selected = tab == 3, onClick = { tab = 3 }, icon = { Icon(Icons.Default.PieChart, null) }, label = { Text("Summary") })
            }
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            Header(allowanceLeft, totalSpent, pendingBills)
            when (tab) {
                0 -> CalendarScreen(selectedDay, { selectedDay = it }, daySpent, dayLimit, expenses, { tab = 1 })
                1 -> AddScreen(selectedDay, { selectedDay = it }, amount, { amount = it }, note, { note = it }) {
                    val value = amount.toIntOrNull()
                    if (value != null && value > 0 && note.isNotBlank()) {
                        persistExpenses(expenses + Expense(System.currentTimeMillis(), selectedDay, value, note.trim()))
                        amount = ""; note = ""; tab = 0
                    }
                }
                2 -> BillsScreen(bills) { idx, checked ->
                    persistBills(bills.mapIndexed { i, b -> if (i == idx) b.copy(done = checked) else b })
                }
                else -> SummaryScreen(totalSpent, allowanceLeft, pendingBills, lenderReceived, pfReceived,
                    { lenderReceived = it; saveReceipts(lenderReceived, pfReceived) },
                    { pfReceived = it; saveReceipts(lenderReceived, pfReceived) }, expenses)
            }
        }
    }
}

@Composable
fun Header(left: Int, spent: Int, pending: Int) {
    Column(Modifier.fillMaxWidth().background(Ink).padding(20.dp)) {
        Text("MY MONEY MANAGER", color = Color(0xFFBBD3C9), fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
        Text("December 2026", color = Color.White, fontSize = 27.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            MetricCard("Allowance left", money(left), Modifier.weight(1f))
            MetricCard("Spent so far", money(spent), Modifier.weight(1f))
        }
        Spacer(Modifier.height(10.dp))
        Text("Salary ₹18,936  •  Pending bills ${money(pending)}", color = Color(0xFFD6E3DD), fontSize = 12.sp)
    }
}
@Composable
fun MetricCard(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier.background(Color(0xFF21413D), RoundedCornerShape(14.dp)).padding(14.dp)) {
        Text(label, color = Color(0xFFBBD3C9), fontSize = 11.sp)
        Text(value, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
    }
}
@Composable
fun CalendarScreen(day: Int, select: (Int) -> Unit, spent: Int, limit: Int, expenses: List<Expense>, add: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Text("Select a date", fontWeight = FontWeight.Bold, fontSize = 18.sp)
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            listOf("S","M","T","W","T","F","S").forEach { Text(it, Modifier.weight(1f), color = Color.Gray, textAlign = androidx.compose.ui.text.style.TextAlign.Center, fontSize = 12.sp) }
        }
        val offset = 2 // Dec 1, 2026 is Tuesday
        for (week in 0..4) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                for (col in 0..6) {
                    val d = week * 7 + col - offset + 1
                    if (d in 1..31) {
                        val has = expenses.any { it.day == d }
                        Column(Modifier.weight(1f).padding(vertical = 4.dp).background(if (day == d) Mint else Color.White, RoundedCornerShape(10.dp))
                            .clickable { select(d) }.padding(vertical = 9.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("$d", color = if (day == d) Green else Ink, fontWeight = FontWeight.Bold)
                            Text(if (has) "●" else "₹${limitFor(d)}", fontSize = 8.sp, color = if (has) Green else Color.Gray)
                        }
                    } else Spacer(Modifier.weight(1f))
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
            Text("$day December 2026", fontWeight = FontWeight.Bold, fontSize = 18.sp)
            AssistChip(onClick = {}, label = { Text(if (spent > limit) "Over limit" else "Within limit") })
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            InfoTile("Daily limit", money(limit), Modifier.weight(1f))
            InfoTile("Spent today", money(spent), Modifier.weight(1f))
        }
        Spacer(Modifier.height(12.dp))
        Text("Transactions", fontWeight = FontWeight.Bold)
        val todays = expenses.filter { it.day == day }
        if (todays.isEmpty()) Text("No expenses recorded for this date.", color = Color.Gray, modifier = Modifier.padding(vertical = 10.dp))
        else LazyColumn(Modifier.weight(1f)) { items(todays) { e -> ExpenseRow(e) } }
        Spacer(Modifier.height(10.dp))
        Button(onClick = add, modifier = Modifier.fillMaxWidth()) { Icon(Icons.Default.Add, null); Spacer(Modifier.width(6.dp)); Text("Add expense for $day December") }
    }
}
@Composable fun InfoTile(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier.padding(vertical = 8.dp).background(Color.White, RoundedCornerShape(12.dp)).padding(14.dp)) {
        Text(label, color = Color.Gray, fontSize = 11.sp); Text(value, fontWeight = FontWeight.Bold, fontSize = 20.sp)
    }
}
@Composable fun ExpenseRow(e: Expense) {
    Row(Modifier.fillMaxWidth().padding(vertical = 7.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(e.note, modifier = Modifier.weight(1f), fontSize = 14.sp); Text(money(e.amount), fontWeight = FontWeight.Bold)
    }
}
@Composable
fun AddScreen(day: Int, setDay: (Int) -> Unit, amount: String, setAmount: (String) -> Unit, note: String, setNote: (String) -> Unit, save: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("Record an expense", fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Text("Date: December 2026")
        var expanded by remember { mutableStateOf(false) }
        Box {
            OutlinedButton(onClick = { expanded = true }) { Text("$day December"); Icon(Icons.Default.ArrowDropDown, null) }
            DropdownMenu(expanded, { expanded = false }) {
                (1..31).forEach { DropdownMenuItem(text = { Text("$it December") }, onClick = { setDay(it); expanded = false }) }
            }
        }
        OutlinedTextField(value = amount, onValueChange = setAmount, label = { Text("Amount (₹)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = note, onValueChange = setNote, label = { Text("What was it spent on?") }, modifier = Modifier.fillMaxWidth())
        Text("Daily limits are guidelines, not a reason to skip necessary food or travel.", color = Color.Gray, fontSize = 12.sp)
        Button(onClick = save, enabled = (amount.toIntOrNull() ?: 0) > 0 && note.isNotBlank(), modifier = Modifier.fillMaxWidth()) { Text("Save expense") }
    }
}
@Composable
fun BillsScreen(bills: List<Bill>, toggle: (Int, Boolean) -> Unit) {
    Column(Modifier.fillMaxSize().padding(18.dp)) {
        Text("December pending bills", fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Text("Mark each bill only after payment.", color = Color.Gray, fontSize = 12.sp)
        Spacer(Modifier.height(12.dp))
        bills.forEachIndexed { i, b ->
            Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = b.done, onCheckedChange = { toggle(i, it) })
                Column(Modifier.weight(1f)) { Text(b.title, fontWeight = FontWeight.Medium); Text(if (b.done) "Paid" else "Pending", color = Color.Gray, fontSize = 11.sp) }
                Text(money(b.amount), fontWeight = FontWeight.Bold)
            }
            HorizontalDivider()
        }
        Spacer(Modifier.height(12.dp))
        Text("Electricity is estimated at ₹400. Update the bill amount if your actual bill differs.", color = Color.Gray, fontSize = 12.sp)
    }
}
@Composable
fun SummaryScreen(spent: Int, left: Int, pending: Int, lender: Boolean, pf: Boolean,
                  setLender: (Boolean) -> Unit, setPf: (Boolean) -> Unit, expenses: List<Expense>) {
    Column(Modifier.fillMaxSize().padding(18.dp)) {
        Text("Monthly overview", fontSize = 22.sp, fontWeight = FontWeight.Bold)
        SummaryLine("Salary received", money(18936))
        SummaryLine("Fixed payments already made", money(12765))
        SummaryLine("Pending bills", money(pending))
        SummaryLine("Daily expenses recorded", money(spent))
        SummaryLine("Daily allowance remaining", money(left), true)
        HorizontalDivider(Modifier.padding(vertical = 12.dp))
        Text("Expected receipts", fontWeight = FontWeight.Bold)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(lender, setLender); Column { Text("₹1,500 lender repayment"); Text(if (lender) "Received" else "Expected tonight", color = Color.Gray, fontSize = 11.sp) }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(pf, setPf); Column { Text("₹1,800 PF"); Text(if (pf) "Received" else "Expected mid-month", color = Color.Gray, fontSize = 11.sp) }
        }
        Text("Receipts are tracked separately and do not automatically increase your spending allowance.", color = Color.Gray, fontSize = 12.sp)
        HorizontalDivider(Modifier.padding(vertical = 12.dp))
        Text("Expense history", fontWeight = FontWeight.Bold)
        expenses.forEach { ExpenseRow(it) }
    }
}
@Composable fun SummaryLine(label: String, value: String, highlight: Boolean = false) {
    Row(Modifier.fillMaxWidth().padding(vertical = 7.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = if (highlight) Green else Ink, fontWeight = if (highlight) FontWeight.Bold else FontWeight.Normal)
        Text(value, fontWeight = FontWeight.Bold, color = if (highlight) Green else Ink)
    }
}
private fun limitFor(day: Int): Int {
    val dow = java.util.Calendar.getInstance().apply { set(2026, 11, day) }.get(java.util.Calendar.DAY_OF_WEEK)
    return when (dow) { java.util.Calendar.SATURDAY, java.util.Calendar.SUNDAY -> 126; java.util.Calendar.TUESDAY, java.util.Calendar.THURSDAY -> 130; else -> 70 }
}
private fun readExpenses(raw: String?): List<Expense> {
    if (raw == null) return listOf(Expense(1, 1, 226, "Tea shop lending + food + tea + cigarettes"))
    return try { val a = JSONArray(raw); (0 until a.length()).map { val o = a.getJSONObject(it); Expense(o.getLong("id"), o.getInt("day"), o.getInt("amount"), o.getString("note")) } }
    catch (_: Exception) { emptyList() }
}
private fun readBills(raw: String?): List<Bill> {
    if (raw == null) return listOf(Bill("Electricity (estimate)", 400, false), Bill("Uma's tuition", 1200, false), Bill("Mobile recharge", 349, false), Bill("Groceries & essentials", 1000, false))
    return try { val a = JSONArray(raw); (0 until a.length()).map { val o = a.getJSONObject(it); Bill(o.getString("title"), o.getInt("amount"), o.getBoolean("done")) } }
    catch (_: Exception) { emptyList() }
}
