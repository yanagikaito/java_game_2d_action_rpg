package entity.type;

public record HeartType() implements EntityType {

    @Override
    public int typeId() {
        return 21;
    }

    @Override
    public String name() {
        return "heart";
    }
}