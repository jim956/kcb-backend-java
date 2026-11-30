package cn.kcb.chat.dto;

import java.util.List;

public record MessageBatch(List<Long> seqs) {
}