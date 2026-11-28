package cn.kcb.assistant.service;

import cn.kcb.assistant.dto.AssistantStart;
import cn.kcb.assistant.dto.Branch;
import cn.kcb.assistant.dto.Evidence;
import cn.kcb.assistant.dto.Event;
import cn.kcb.assistant.dto.History;
import cn.kcb.assistant.dto.Reference;
import cn.kcb.assistant.dto.Room;
import cn.kcb.assistant.dto.Run;
import java.util.List;

public interface AssistantService {
    List<Room> rooms(long owner);

    Branch room(long owner, String title);

    List<Branch> branches(long owner, String room);

    Branch branch(long owner, String room, String anchor);

    List<History> history(long owner, String branch);

    List<Reference> references(long owner, String message) throws Exception;

    Evidence resolve(long owner, String message, String domain, int index) throws Exception;

    String start(long owner, String authorization, AssistantStart start);

    Run run(long owner, String id);

    List<Event> events(String run, long after);

    Object tool(String run, String domain) throws Exception;
}