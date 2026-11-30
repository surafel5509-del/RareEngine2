package com.unitymobile.app.demos;

import com.unitymobile.engine.scene.Component;
import com.unitymobile.engine.math.Vector3;

/** Continuously rotates the owning GameObject around its local Y axis (showcase spinner). */
public final class Spin extends Component {

    public float degreesPerSecond = 35f;

    @Override
    public void update() {
        // Use a small fixed step scaled by delta time for frame-rate independence.
        float dt = com.unitymobile.engine.time.Time.getDeltaTime();
        getTransform().rotate(new Vector3(0f, degreesPerSecond * dt, 0f));
    }
}
