package org.example.knowledgehub.ai.tools;


import dev.langchain4j.agent.tool.P;
import dev.langchain4j.agent.tool.Tool;
import dev.langchain4j.agent.tool.ToolMemoryId;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.example.knowledgehub.model.vo.classroom.ClassroomVO;
import org.example.knowledgehub.service.ClassroomService;

import java.util.List;

/**
 * 查询数据库工具
 */
@Slf4j
public class SelectDatabaseTools {

    @Resource
    private ClassroomService classroomService;

//    @Tool("查询当前用户问某个班级有多少人")
//    public Integer getClassroomMemberCount(@ToolMemoryId Long userId,
//                                           @P("班级码，对应数据库字段: code") String code){
//
//    }
}
