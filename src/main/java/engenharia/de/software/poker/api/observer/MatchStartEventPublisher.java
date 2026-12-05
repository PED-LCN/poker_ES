package engenharia.de.software.poker.api.observer;

import engenharia.de.software.poker.api.model.entity.Match;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

@Component
public class MatchStartEventPublisher implements MatchStartSubject {

    private final List<MatchStartObserver> observers = new CopyOnWriteArrayList<>();

    public MatchStartEventPublisher() {
    }

    @Autowired
    public MatchStartEventPublisher(List<MatchStartObserver> initialObservers) {
        if (initialObservers != null) {
            initialObservers.forEach(this::attach);
        }
    }

    @Override
    public void attach(MatchStartObserver observer) {
        if (observer != null && !observers.contains(observer)) {
            observers.add(observer);
        }
    }

    @Override
    public void detach(MatchStartObserver observer) {
        observers.remove(observer);
    }

    @Override
    public void notifyMatchStarted(Match match) {
        for (MatchStartObserver observer : observers) {
            observer.onMatchStarted(match);
        }
    }
}