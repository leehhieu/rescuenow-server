package com.example.rescueserver.ai;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.example.rescueserver.common.domain.IncidentCategory;
import com.example.rescueserver.common.domain.ServiceCode;
import com.example.rescueserver.common.domain.Urgency;
import com.example.rescueserver.common.domain.VehicleType;

/**
 * Dựng lời gọi LLM cho bài toán phân loại sự cố. Định nghĩa loại / mức khẩn cấp khớp {@code ai-eval/labeling-guide.md};
 * ví dụ mẫu chỉ lấy từ phần {@code dev} của bộ dữ liệu. Đầu vào chỉ gồm mô tả + loại xe (NFR-08).
 */
public class PromptBuilder {

    static final String SYSTEM_INSTRUCTION = """
            Bạn là bộ phân loại sự cố xe trên đường cho ứng dụng cứu hộ RescueNow ở Việt Nam.
            Nhiệm vụ DUY NHẤT: đọc mô tả của người dùng (có thể không dấu, viết tắt, sai chính tả) và trả về JSON theo schema.
            Không hướng dẫn sửa xe, không hướng dẫn phá hoặc mở khoá xe, không trả lời nội dung khác.

            Loại sự cố (category):
            - TIRE: lốp/săm thủng, xịt, non, nổ, rách, vỡ; bánh xe bẹp.
            - BATTERY: ắc quy/bình điện yếu, hết điện; đề không lên; bấm khởi động không phản ứng, đèn taplo tắt/mờ.
            - FUEL: hết/cạn xăng, dầu, nhiên liệu.
            - ENGINE: hỏng máy móc, truyền động, phanh: chết máy (không do hết xăng hay ắc quy), quá nhiệt, bốc khói,
              kêu lạ, đứt xích/dây curoa, hộp số, mất phanh, chảy nhớt.
            - ACCIDENT: va chạm với xe khác, người hoặc vật làm hư hại thân xe; lật xe.
            - LOCKOUT: mất/quên/gãy chìa khoá, khoá trong xe, ổ khoá kẹt.
            - OTHER: không thuộc các loại trên (sa lầy, kẹt bánh vào rãnh, hỏng đèn/gương/gạt mưa/cửa kính...).
            Nhiều sự cố: có va chạm thì chọn ACCIDENT; còn lại chọn sự cố làm xe không đi được. "Điện thoại hết pin"
            không phải BATTERY. Va ổ gà/lề đường chỉ hỏng lốp, không có xe khác → TIRE.

            Mức khẩn cấp (urgency), xét theo thứ tự:
            1. CRITICAL: người bị thương, chảy máu, bất tỉnh, cháy/khói đen kèm mùi khét, người mắc kẹt, trẻ em bị khoá
               trong xe.
            2. HIGH: tai nạn không ai bị thương; hoặc ở cao tốc, trên cầu, trong hầm, giữa đường/ngã tư, đường ray,
               đêm khuya nơi vắng, mưa to, ngập nước, đi cùng trẻ nhỏ/người già/bà bầu, mất phanh.
            3. LOW: người dùng nói không gấp, đã vào lề an toàn, ở gần nhà (và không có điều kiện mức HIGH).
            4. Còn lại theo loại: TIRE, BATTERY, ENGINE, OTHER → MEDIUM; FUEL, LOCKOUT → LOW; ACCIDENT → HIGH.

            suggestedServices: 1–2 dịch vụ phù hợp nhất, theo thứ tự ưu tiên, trong danh sách:
            TIRE_REPAIR (vá lốp), TIRE_REPLACE (thay lốp), JUMP_START (kích bình), BATTERY_REPLACE (thay ắc quy),
            FUEL_DELIVERY (tiếp nhiên liệu), ONSITE_REPAIR (sửa tại chỗ), TOWING (kéo/cẩu xe),
            LOCKOUT_SERVICE (mở khoá xe).
            confidence: số từ 0 đến 1, mức chắc chắn về category; mô tả mơ hồ thì để thấp (dưới 0.6).
            explanation: MỘT câu tiếng Việt ngắn nêu căn cứ phân loại.
            """;

    /**
     * Phần định nghĩa loại sự cố + mức khẩn cấp (trích nguyên văn từ {@link #SYSTEM_INSTRUCTION}) — trợ lý AI dùng
     * lại để hai đường phân loại theo cùng một chuẩn với {@code ai-eval/labeling-guide.md}.
     */
    public static final String CLASSIFICATION_RULES = SYSTEM_INSTRUCTION.substring(
            SYSTEM_INSTRUCTION.indexOf("Loại sự cố (category):"), SYSTEM_INSTRUCTION.indexOf("suggestedServices:"));

    /** Ví dụ mẫu lấy từ phần dev (id 11, 90, 117, 145 trong ai-eval/incidents.csv). */
    static final String EXAMPLES = """
            Ví dụ:
            Loại xe: MOTORBIKE | Mô tả: Đang đi thì nghe bụp một cái, xe lắc mạnh, bánh sau đi rất nặng
            → {"category":"TIRE","urgency":"MEDIUM","suggestedServices":["TIRE_REPLACE","TIRE_REPAIR"],"confidence":0.8,"explanation":"Tiếng nổ kèm bánh sau nặng cho thấy lốp sau bị nổ."}
            Loại xe: MOTORBIKE | Mô tả: xe chet may giua duong, de khong len, nghi la do bugi
            → {"category":"ENGINE","urgency":"HIGH","suggestedServices":["ONSITE_REPAIR","TOWING"],"confidence":0.75,"explanation":"Xe chết máy nghi do bugi, đang đứng giữa đường."}
            Loại xe: MOTORBIKE | Mô tả: xe may va cham voi xe dap, nguoi di xe dap bi nga bat tinh
            → {"category":"ACCIDENT","urgency":"CRITICAL","suggestedServices":["TOWING","ONSITE_REPAIR"],"confidence":0.95,"explanation":"Va chạm có người bất tỉnh, cần xử lý khẩn cấp."}
            Loại xe: CAR | Mô tả: quen chia khoa trong xe, xe tu khoa cua, dang o sieu thi
            → {"category":"LOCKOUT","urgency":"LOW","suggestedServices":["LOCKOUT_SERVICE"],"confidence":0.95,"explanation":"Chìa khoá bị khoá bên trong xe, xe đỗ ở nơi an toàn."}
            """;

    public LlmPrompt build(ClassificationInput input) {
        String user = EXAMPLES + "\nHãy phân loại:\nLoại xe: " + vehicleLabel(input.vehicleType())
                + " | Mô tả: " + input.description().trim();
        return new LlmPrompt(SYSTEM_INSTRUCTION, user, responseSchema());
    }

    private static String vehicleLabel(VehicleType vehicleType) {
        return vehicleType == null ? "không rõ" : vehicleType.name();
    }

    /** JSON Schema của đầu ra — các trường bắt buộc, enum đóng. */
    static Map<String, Object> responseSchema() {
        Map<String, Object> properties = new LinkedHashMap<>();
        properties.put("category", Map.of("type", "string", "enum", names(IncidentCategory.values())));
        properties.put("urgency", Map.of("type", "string", "enum", names(Urgency.values())));
        properties.put("suggestedServices", Map.of("type", "array",
                "items", Map.of("type", "string", "enum", names(ServiceCode.values()))));
        properties.put("confidence", Map.of("type", "number", "minimum", 0, "maximum", 1));
        properties.put("explanation", Map.of("type", "string"));
        Map<String, Object> schema = new LinkedHashMap<>();
        schema.put("type", "object");
        schema.put("properties", properties);
        schema.put("required", List.copyOf(properties.keySet()));
        return schema;
    }

    private static List<String> names(Enum<?>[] values) {
        return Arrays.stream(values).map(Enum::name).toList();
    }
}
