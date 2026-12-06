package engenharia.de.software.poker.api.service;

import engenharia.de.software.poker.api.model.enums.HandCategory;

import java.util.List;

public record HandValue(HandCategory category, List<Integer> tieBreakers) implements Comparable<HandValue> {
    public HandValue {
        tieBreakers = List.copyOf(tieBreakers);
    }

    @Override
    public int compareTo(HandValue other) {
        int categoryComparison = Integer.compare(category.ordinal(), other.category.ordinal());
        if (categoryComparison != 0) return categoryComparison;
        for (int i = 0; i < Math.min(tieBreakers.size(), other.tieBreakers.size()); i++) {
            int comparison = Integer.compare(tieBreakers.get(i), other.tieBreakers.get(i));
            if (comparison != 0) return comparison;
        }
        return Integer.compare(tieBreakers.size(), other.tieBreakers.size());
    }

    public long points() {
        long points = category.ordinal();
        for (int i = 0; i < 5; i++) {
            points = points * 15 + (i < tieBreakers.size() ? tieBreakers.get(i) : 0);
        }
        return points;
    }
}
