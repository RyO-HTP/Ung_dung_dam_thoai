package com.example.damthoai.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.damthoai.data.AppStartPrefs
import com.example.damthoai.data.Channel
import com.example.damthoai.data.Member
import com.example.damthoai.data.TeamChannels
import com.example.damthoai.data.TeamRole
import com.example.damthoai.data.seatFor
import com.example.damthoai.resources.Res
import com.example.damthoai.resources.ic_search
import com.example.damthoai.ui.components.AppToast
import com.example.damthoai.ui.components.AvatarCircle
import com.example.damthoai.ui.components.IosGroup
import com.example.damthoai.ui.components.IosLargeTitle
import com.example.damthoai.ui.components.IosNavBar
import com.example.damthoai.ui.components.IosRow
import com.example.damthoai.ui.components.IosSectionFooter
import com.example.damthoai.ui.components.IosSectionHeader
import com.example.damthoai.ui.components.IosType
import com.example.damthoai.ui.components.ServerStatusBanner
import com.example.damthoai.ui.event.EventMembersViewModel
import com.example.damthoai.ui.theme.Pal
import org.jetbrains.compose.resources.painterResource

/**
 * Tab Thành viên: ai đang online, chia theo phòng ban. Chủ sự kiện chạm một người để
 * mở trang chi tiết (đổi cấp, đổi phòng ban, gọi khẩn riêng, xoá khỏi sự kiện).
 * [onBack] = null khi màn này là một tab (không có nút quay lại).
 */
@Composable
fun EventMembersScreen(
    onBack: (() -> Unit)?,
    modifier: Modifier = Modifier,
    groups: List<Channel> = emptyList(),
    viewModel: EventMembersViewModel = viewModel { EventMembersViewModel() },
    onEmergencyCall: ((memberId: String) -> Unit)? = null
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var selectedMemberId by remember { mutableStateOf<String?>(null) }
    val selectedMember = uiState.members.firstOrNull { it.id == selectedMemberId }
    val canEdit = viewModel.canEditMembers
    val myUserId = remember { AppStartPrefs.getUserId() }

    if (selectedMember != null) {
        MemberDetail(
            member = selectedMember,
            groups = groups,
            onBack = { selectedMemberId = null },
            onSave = { seat ->
                if (viewModel.assignSeat(selectedMember, seat)) {
                    AppToast.show("Đã chuyển ${selectedMember.name} sang ${seat.role.levelLabel}")
                    selectedMemberId = null
                } else {
                    AppToast.show("Chưa kết nối máy chủ, chưa đổi được vai trò.")
                }
            },
            onRemove = {
                if (viewModel.kick(selectedMember)) {
                    AppToast.show("Đã xoá ${selectedMember.name} khỏi sự kiện")
                } else {
                    AppToast.show("Chưa kết nối máy chủ, chưa xoá được.")
                }
                selectedMemberId = null
            },
            onEmergencyCall = onEmergencyCall?.let { call -> { call(selectedMember.id) } },
            modifier = modifier
        )
        return
    }

    // Nhóm theo kênh phòng ban; trưởng ban nằm ở Ban chỉ huy
    val sections = uiState.filteredMembers
        .groupBy { TeamChannels.channelName(it.seat.groupId, it.seat.groupName) }
        .toList()
        .sortedWith(compareBy({ if (it.first == TeamChannels.COMMAND_NAME) 0 else 1 }, { it.first }))
    val departmentCount = uiState.members.map { it.seat.groupId }.distinct().size

    Column(
        modifier
            .fillMaxSize()
            .background(Pal.groupedBg)
            .statusBarsPadding()
    ) {
        if (onBack != null) IosNavBar(title = "", onBack = onBack, backLabel = "Quay lại")
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            IosLargeTitle(
                title = "Thành viên",
                subtitle = {
                    Text(
                        "${uiState.members.size} online · $departmentCount phòng ban",
                        style = IosType.Footnote,
                        color = Pal.secondaryLabel
                    )
                }
            )
            ServerStatusBanner(Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
            IosSearchField(
                value = uiState.searchQuery,
                onValueChange = viewModel::setSearchQuery,
                placeholder = "Tìm theo tên",
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
            )
            if (sections.isEmpty()) {
                Text(
                    if (uiState.searchQuery.isBlank()) "Chưa có ai online." else "Không tìm thấy ai.",
                    style = IosType.Subhead,
                    color = Pal.secondaryLabel,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(top = 40.dp)
                )
            }
            sections.forEach { (department, members) ->
                IosSectionHeader(department)
                IosGroup {
                    members.forEachIndexed { index, member ->
                        val editable = canEdit && !member.isOrganizer && member.id != myUserId
                        val subtitle = buildList {
                            if (member.isOrganizer) add("Chủ sự kiện")
                            add(member.seat.role.title)
                            if (member.roleTitle.isNotBlank() && member.roleTitle != member.seat.role.title &&
                                member.roleTitle != "Ban tổ chức" && member.roleTitle != "Thành viên"
                            ) add(member.roleTitle)
                            if (member.isTalking) add("đang nói")
                        }.joinToString(" · ")
                        IosRow(
                            title = member.name,
                            subtitle = subtitle,
                            leading = { AvatarCircle(member.name, 32.dp) },
                            chevron = editable,
                            showDivider = index < members.lastIndex,
                            onClick = when {
                                editable -> ({ selectedMemberId = member.id })
                                canEdit -> ({ AppToast.show("Chủ sự kiện luôn là Cấp 1 · Ban chỉ huy.") })
                                else -> null
                            }
                        )
                    }
                }
            }
            if (!canEdit && sections.isNotEmpty()) {
                IosSectionFooter("Chỉ chủ sự kiện được đổi cấp và phòng ban.")
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun MemberDetail(
    member: Member,
    groups: List<Channel>,
    onBack: () -> Unit,
    onSave: (com.example.damthoai.data.Seat) -> Unit,
    onRemove: () -> Unit,
    onEmergencyCall: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    // Phòng ban chọn được: danh mục của chủ sự kiện + phòng ban hiện tại của người này (nếu khác)
    val groupOptions = remember(groups, member.seat) {
        val current = member.seat.takeIf { it.role != TeamRole.TRUONG_BAN }
            ?.let { Channel(id = it.groupId, name = TeamChannels.channelName(it.groupId, it.groupName)) }
        (groups.filter { it.id != TeamChannels.COMMAND_ID } + listOfNotNull(current))
            .distinctBy { it.id }
            .ifEmpty { listOf(Channel(id = TeamChannels.GENERAL_ID, name = TeamChannels.GENERAL_NAME)) }
    }
    var role by remember(member.id) { mutableStateOf(member.seat.role) }
    var groupId by remember(member.id) {
        mutableStateOf(member.seat.groupId.takeIf { id -> groupOptions.any { it.id == id } } ?: groupOptions.first().id)
    }
    var picking by remember(member.id) { mutableStateOf<String?>(null) }
    val group = groupOptions.firstOrNull { it.id == groupId } ?: groupOptions.first()
    val newSeat = seatFor(role, group.id, group.name)
    val channelsText = TeamChannels.channelsOf(newSeat).joinToString(" + ") { TeamChannels.channelName(it, newSeat.groupName) }

    Column(
        modifier
            .fillMaxSize()
            .background(Pal.groupedBg)
            .statusBarsPadding()
    ) {
        IosNavBar(
            title = member.name,
            onBack = onBack,
            backLabel = "Thành viên",
            trailingText = "Lưu",
            trailingBold = true,
            trailingEnabled = newSeat != member.seat,
            onTrailing = { onSave(newSeat) }
        )
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            Column(Modifier.fillMaxWidth().padding(vertical = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                AvatarCircle(member.name, 72.dp)
                Spacer(Modifier.height(10.dp))
                Text(member.name, style = IosType.Title2, color = Pal.label)
                if (member.roleTitle.isNotBlank()) {
                    Text(member.roleTitle, style = IosType.Subhead, color = Pal.secondaryLabel)
                }
            }

            IosGroup {
                IosRow(
                    title = "Cấp",
                    value = role.title,
                    chevron = true,
                    onClick = { picking = if (picking == "role") null else "role" }
                )
                if (picking == "role") {
                    TeamRole.entries.forEach { option ->
                        IosRow(
                            title = "   ${option.levelLabel}",
                            trailing = { if (option == role) Text("✓", style = IosType.BodySemibold, color = Pal.tint) },
                            onClick = { role = option; picking = null }
                        )
                    }
                }
                // Trưởng ban luôn ở Ban chỉ huy nên không chọn phòng ban
                if (role != TeamRole.TRUONG_BAN) {
                    IosRow(
                        title = "Phòng ban",
                        value = group.name,
                        chevron = true,
                        showDivider = picking == "group",
                        onClick = { picking = if (picking == "group") null else "group" }
                    )
                    if (picking == "group") {
                        groupOptions.forEachIndexed { index, option ->
                            IosRow(
                                title = "   ${option.name}",
                                trailing = { if (option.id == groupId) Text("✓", style = IosType.BodySemibold, color = Pal.tint) },
                                showDivider = index < groupOptions.lastIndex,
                                onClick = { groupId = option.id; picking = null }
                            )
                        }
                    }
                } else {
                    IosRow(title = "Phòng ban", value = TeamChannels.COMMAND_NAME, showDivider = false)
                }
            }
            IosSectionFooter("Sẽ vào kênh: $channelsText")

            if (onEmergencyCall != null) {
                Spacer(Modifier.height(22.dp))
                IosGroup {
                    IosRow(title = "Gọi khẩn riêng", titleColor = Pal.red, showDivider = false, onClick = onEmergencyCall)
                }
            }
            Spacer(Modifier.height(22.dp))
            IosGroup {
                IosRow(title = "Xoá khỏi sự kiện", titleColor = Pal.red, showDivider = false, onClick = onRemove)
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

/** Ô tìm kiếm kiểu iOS: nền xám nhạt, kính lúp. */
@Composable
fun IosSearchField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(Pal.fill.copy(alpha = if (Pal.isDark) 1f else 0.7f))
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(painterResource(Res.drawable.ic_search), contentDescription = null, tint = Pal.secondaryLabel, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Box(Modifier.weight(1f)) {
            if (value.isEmpty()) Text(placeholder, style = IosType.Body, color = Pal.secondaryLabel)
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = IosType.Body.copy(color = Pal.label),
                cursorBrush = SolidColor(Pal.tint),
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
