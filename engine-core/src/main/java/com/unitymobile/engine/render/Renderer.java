package com.unitymobile.engine.render;

import com.unitymobile.engine.scene.Component;

/** Base class for everything that draws. Mirrors Unity's Renderer component. */
public abstract class Renderer extends Component {

    private boolean castShadows;
    private boolean receiveShadows = true;

    public boolean isCastShadows() {
        return castShadows;
    }

    public void setCastShadows(boolean castShadows) {
        this.castShadows = castShadows;
    }

    public boolean isReceiveShadows() {
        return receiveShadows;
    }

    public void setReceiveShadows(boolean receiveShadows) {
        this.receiveShadows = receiveShadows;
    }
}
