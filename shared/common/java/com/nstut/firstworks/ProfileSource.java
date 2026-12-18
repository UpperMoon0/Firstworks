package com.nstut.firstworks;

import java.io.Reader;
import java.io.IOException;

interface ProfileSource {
    Reader open() throws IOException;
}
