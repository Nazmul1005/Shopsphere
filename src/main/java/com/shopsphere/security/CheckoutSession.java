package com.shopsphere.security;

import com.shopsphere.model.CheckoutReview;
import jakarta.servlet.http.HttpSession;
import java.io.Serializable;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Optional;

public final class CheckoutSession {
    private static final String KEY="checkoutReviews";
    private CheckoutSession() {}
    private static class Reviews implements Serializable {
        private static final long serialVersionUID=1L;
        final LinkedHashMap<String,CheckoutReview> values=new LinkedHashMap<>();
    }
    private static Reviews reviews(HttpSession session) {
        if(session.getAttribute(KEY) instanceof Reviews reviews) return reviews;
        var reviews=new Reviews();session.setAttribute(KEY,reviews);return reviews;
    }
    public static void remember(HttpSession session,CheckoutReview review) {
        synchronized(session) {
            var entries=reviews(session).values;
            entries.values().removeIf(value->value.expired(Instant.now()));
            entries.put(review.token(),review);
            while(entries.size()>5) entries.remove(entries.keySet().iterator().next());
        }
    }
    public static Optional<CheckoutReview> find(HttpSession session,String token) {
        if(token==null || token.length()!=43) return Optional.empty();
        synchronized(session) {
            var review=reviews(session).values.get(token);
            return review!=null && !review.expired(Instant.now()) ? Optional.of(review) : Optional.empty();
        }
    }
    public static CheckoutReview forCart(HttpSession session,long userId,long revision) {
        synchronized(session) {
            CheckoutReview matching=null;
            for(var review:reviews(session).values.values())
                if(review.userId()==userId && review.cartRevision()==revision && !review.expired(Instant.now())) matching=review;
            return matching;
        }
    }
}
